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
import java.util.List;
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
                .andExpect(jsonPath("$.currency").value("COP"))
                .andExpect(jsonPath("$.dueDay").value(nullValue()))
                .andExpect(jsonPath("$.icon").value("REPEAT"));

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
    void createsFixedExpenseWithDueDay() throws Exception {
        Map<String, Object> body = payload("Arriendo", "1500000", "COP");
        body.put("dueDay", 31);

        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDay").value(31))
                .andExpect(jsonPath("$.originalAmount").value(1500000))
                .andExpect(jsonPath("$.currency").value("COP"));
    }

    @Test
    void acceptsEmptyDueDay() throws Exception {
        Map<String, Object> body = payload("Internet", "30", "USD");
        body.put("dueDay", null);

        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDay").value(nullValue()));
    }

    @Test
    void updatesAndClearsDueDayWithoutChangingAmount() throws Exception {
        Map<String, Object> created = payload("Arriendo", "1500000", "COP");
        created.put("dueDay", 5);
        String response = mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(created)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(response).get("id").asText();

        Map<String, Object> updated = payload("Arriendo", "1500000", "COP");
        updated.put("dueDay", 31);
        mockMvc.perform(put("/api/fixed-expenses/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDay").value(31))
                .andExpect(jsonPath("$.originalAmount").value(1500000))
                .andExpect(jsonPath("$.currency").value("COP"));

        Map<String, Object> cleared = payload("Arriendo", "1500000", "COP");
        cleared.put("dueDay", null);
        mockMvc.perform(put("/api/fixed-expenses/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cleared)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDay").value(nullValue()))
                .andExpect(jsonPath("$.originalAmount").value(1500000));
    }

    @Test
    void rejectsDueDayOutsideRange() throws Exception {
        for (Object invalid : new Object[] {0, 32, -1}) {
            Map<String, Object> body = payload("Arriendo", "10", "COP");
            body.put("dueDay", invalid);
            mockMvc.perform(post("/api/fixed-expenses")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.details[*]", hasItem(containsString("vencimiento"))));
        }
    }

    @Test
    void rejectsNonIntegerDueDay() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Arriendo","originalAmount":"10","currency":"COP","dueDay":15.5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("vencimiento"))));

        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"Arriendo","originalAmount":"10","currency":"COP","dueDay":"quince"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("vencimiento"))));
    }

    @Test
    void savesAndUpdatesChosenIconIndependentlyOfCategory() throws Exception {
        Map<String, Object> created = payload("Arriendo", "1500000", "COP");
        created.put("icon", "HOME");
        created.put("dueDay", 5);

        String response = mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(created)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.icon").value("HOME"))
                .andExpect(jsonPath("$.categoryId").value(nullValue()))
                .andExpect(jsonPath("$.dueDay").value(5))
                .andExpect(jsonPath("$.originalAmount").value(1500000))
                .andExpect(jsonPath("$.currency").value("COP"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = objectMapper.readTree(response).get("id").asText();

        Map<String, Object> updated = payload("Arriendo", "1500000", "COP");
        updated.put("icon", "INTERNET");
        updated.put("dueDay", 5);
        mockMvc.perform(put("/api/fixed-expenses/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.icon").value("INTERNET"))
                .andExpect(jsonPath("$.dueDay").value(5))
                .andExpect(jsonPath("$.originalAmount").value(1500000))
                .andExpect(jsonPath("$.currency").value("COP"));
    }

    @Test
    void omittedIconKeepsTheDefaultAlreadyUsedInTheInterface() throws Exception {
        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Internet", "30", "USD"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.icon").value("REPEAT"))
                .andExpect(jsonPath("$.originalAmount").value(30))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void rejectsUnknownIcon() throws Exception {
        Map<String, Object> body = payload("Arriendo", "10", "COP");
        body.put("icon", "DESCONOCIDO");

        mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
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
    void reordersFixedExpensesAndKeepsTheirBusinessFields() throws Exception {
        Map<String, Object> rent = payload("Arriendo", "1500000", "COP");
        rent.put("dueDay", 5);
        rent.put("icon", "HOME");
        String rentId = createFixedExpense(rent);

        Map<String, Object> internet = payload("Internet", "30", "USD");
        internet.put("dueDay", 12);
        internet.put("icon", "INTERNET");
        String internetId = createFixedExpense(internet);

        mockMvc.perform(put("/api/fixed-expenses/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("ids", List.of(internetId, rentId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(internetId))
                .andExpect(jsonPath("$[0].description").value("Internet"))
                .andExpect(jsonPath("$[0].originalAmount").value(30))
                .andExpect(jsonPath("$[0].currency").value("USD"))
                .andExpect(jsonPath("$[0].dueDay").value(12))
                .andExpect(jsonPath("$[0].icon").value("INTERNET"))
                .andExpect(jsonPath("$[0].sortOrder").value(0))
                .andExpect(jsonPath("$[1].id").value(rentId))
                .andExpect(jsonPath("$[1].description").value("Arriendo"))
                .andExpect(jsonPath("$[1].originalAmount").value(1500000))
                .andExpect(jsonPath("$[1].currency").value("COP"))
                .andExpect(jsonPath("$[1].dueDay").value(5))
                .andExpect(jsonPath("$[1].icon").value("HOME"))
                .andExpect(jsonPath("$[1].sortOrder").value(1));

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(internetId))
                .andExpect(jsonPath("$[1].id").value(rentId));

        Map<String, Object> edited = payload("Internet fibra", "35", "USD");
        edited.put("dueDay", 12);
        edited.put("icon", "INTERNET");
        mockMvc.perform(put("/api/fixed-expenses/" + internetId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(edited)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sortOrder").value(0))
                .andExpect(jsonPath("$.description").value("Internet fibra"));

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(jsonPath("$[0].id").value(internetId))
                .andExpect(jsonPath("$[1].id").value(rentId));
    }

    @Test
    void rejectsAnIncompleteOrUnknownReorder() throws Exception {
        String rentId = createFixedExpense(payload("Arriendo", "10", "COP"));
        createFixedExpense(payload("Internet", "30", "USD"));

        mockMvc.perform(put("/api/fixed-expenses/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("ids", List.of(rentId)))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/fixed-expenses/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "ids", List.of(rentId, "00000000-0000-0000-0000-000000000001")))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/fixed-expenses"))
                .andExpect(jsonPath("$[0].description").value("Arriendo"))
                .andExpect(jsonPath("$[1].description").value("Internet"));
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

    private String createFixedExpense(Map<String, Object> body) throws Exception {
        String response = mockMvc.perform(post("/api/fixed-expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("id").asText();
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
