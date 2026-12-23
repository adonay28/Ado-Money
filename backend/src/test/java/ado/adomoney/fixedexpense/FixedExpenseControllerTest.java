package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.period.Period;
import ado.adomoney.period.PeriodRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class FixedExpenseControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FixedExpenseRepository repository;

    @Autowired
    private MovementRepository movementRepository;

    @Autowired
    private PeriodRepository periodRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        movementRepository.deleteAll();
        repository.deleteAll();
        periodRepository.deleteAll();
    }

    @Test
    void createsAndListsFixedExpenses() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Arriendo", "1500000", "COP"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Arriendo"))
                .andExpect(jsonPath("$.originalAmount").value(1500000))
                .andExpect(jsonPath("$.currency").value("COP"));

        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Internet", "30", "USD"))))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].description").value("Arriendo"))
                .andExpect(jsonPath("$[1].description").value("Internet"));
    }

    @Test
    void trimsDescriptionWhenCreating() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("  Arriendo  ", "10", "COP"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Arriendo"));
    }

    @Test
    void rejectsBlankDescription() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("   ", "10", "COP"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("descripción"))));
    }

    @Test
    void rejectsNonPositiveAmount() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Arriendo", "0", "COP"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("importe"))));
    }

    @Test
    void updatesFixedExpense() throws Exception {
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("10"), MovementCurrency.COP));

        mockMvc.perform(put("/api/fixed-expenses/" + fixedExpense.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Arriendo nuevo", "20", "USD"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fixedExpense.getId()))
                .andExpect(jsonPath("$.description").value("Arriendo nuevo"))
                .andExpect(jsonPath("$.originalAmount").value(20))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void rejectsUpdateOfUnknownFixedExpense() throws Exception {
        mockMvc.perform(put("/api/fixed-expenses/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Arriendo", "10", "COP"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesFixedExpense() throws Exception {
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("10"), MovementCurrency.COP));

        mockMvc.perform(delete("/api/fixed-expenses/" + fixedExpense.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void appliesCopFixedExpenseToPeriod() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("1500000.005"), MovementCurrency.COP));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andExpect(jsonPath("$.description").value("Arriendo"))
                .andExpect(jsonPath("$.originalAmount").value(1500000.005))
                .andExpect(jsonPath("$.currency").value("COP"))
                .andExpect(jsonPath("$.exchangeRateCop").value(nullValue()))
                .andExpect(jsonPath("$.amountCop").value(1500000.01))
                .andExpect(jsonPath("$.periodId").value(period.getId()))
                .andExpect(jsonPath("$.fixedExpenseId").value(fixedExpense.getId()));
    }

    @Test
    void appliesUsdFixedExpenseWithCapturedRate() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Internet", new BigDecimal("30"), MovementCurrency.USD));

        Map<String, Object> payload = applyPayload(period.getId());
        payload.put("exchangeRateCop", "4000.555");

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4000.555))
                .andExpect(jsonPath("$.amountCop").value(120016.65));
    }

    @Test
    void appliesEurFixedExpenseWithCapturedRate() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Hosting", new BigDecimal("30"), MovementCurrency.EUR));

        Map<String, Object> payload = applyPayload(period.getId());
        payload.put("exchangeRateCop", "4500.555");

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4500.555))
                .andExpect(jsonPath("$.amountCop").value(135016.65));
    }

    @Test
    void rejectsEurFixedExpenseWithoutRate() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Hosting", new BigDecimal("30"), MovementCurrency.EUR));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tasa")));
    }

    @Test
    void rejectsUsdFixedExpenseWithoutRate() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Internet", new BigDecimal("30"), MovementCurrency.USD));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("tasa")));
    }

    @Test
    void rejectsApplyingSameFixedExpenseTwiceToSamePeriod() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("10"), MovementCurrency.COP));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isConflict());
    }

    @Test
    void allowsSameFixedExpenseInDifferentPeriods() throws Exception {
        Period first = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));
        Period second = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 24)));
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("10"), MovementCurrency.COP));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(first.getId()))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(second.getId()))))
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsApplyToUnknownPeriod() throws Exception {
        FixedExpense fixedExpense = repository.saveAndFlush(
                new FixedExpense("Arriendo", new BigDecimal("10"), MovementCurrency.COP));

        mockMvc.perform(post("/api/fixed-expenses/" + fixedExpense.getId() + "/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload("999999"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsApplyOfUnknownFixedExpense() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));

        mockMvc.perform(post("/api/fixed-expenses/999999/apply")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyPayload(period.getId()))))
                .andExpect(status().isNotFound());
    }

    private Map<String, Object> payload(String description, String amount, String currency) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("description", description);
        payload.put("originalAmount", amount);
        payload.put("currency", currency);
        return payload;
    }

    private Map<String, Object> applyPayload(String periodId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("periodId", periodId);
        return payload;
    }
}
