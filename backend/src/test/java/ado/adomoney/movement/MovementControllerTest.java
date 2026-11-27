package ado.adomoney.movement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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

import static ado.adomoney.movement.MovementCurrency.COP;
import static ado.adomoney.movement.MovementCurrency.EUR;
import static ado.adomoney.movement.MovementCurrency.USD;
import ado.adomoney.period.Period;
import ado.adomoney.period.PeriodRepository;
import static ado.adomoney.movement.MovementType.EXPENSE;
import static ado.adomoney.movement.MovementType.INCOME;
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
class MovementControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MovementRepository repository;

    @Autowired
    private PeriodRepository periodRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        repository.deleteAll();
        periodRepository.deleteAll();
    }

    @Test
    void createsMovementWithoutDateLinkedToPeriod() throws Exception {
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "INCOME");
        payload.put("description", "Saldo inicial");
        payload.put("originalAmount", "100.005");
        payload.put("currency", "COP");
        payload.put("periodId", period.getId());

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").value(nullValue()))
                .andExpect(jsonPath("$.periodId").value(period.getId()))
                .andExpect(jsonPath("$.amountCop").value(100.01));
    }

    @Test
    void createsCopMovementWithoutRateAndRoundsCopEquivalent() throws Exception {
        Map<String, Object> payload = payload(EXPENSE, "100.005", COP, null);

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("EXPENSE"))
                .andExpect(jsonPath("$.originalAmount").value(100.005))
                .andExpect(jsonPath("$.currency").value("COP"))
                .andExpect(jsonPath("$.exchangeRateCop").value(nullValue()))
                .andExpect(jsonPath("$.amountCop").value(100.01));
    }

    @ParameterizedTest
    @EnumSource(MovementType.class)
    void createsUsdMovementForBothExpensesAndIncomes(MovementType type) throws Exception {
        Map<String, Object> payload = payload(type, "2", USD, "4000.555");

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value(type.name()))
                .andExpect(jsonPath("$.originalAmount").value(2))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4000.555))
                .andExpect(jsonPath("$.amountCop").value(8001.11));
    }

    @ParameterizedTest
    @EnumSource(MovementType.class)
    void createsEurMovementForBothExpensesAndIncomes(MovementType type) throws Exception {
        Map<String, Object> payload = payload(type, "2", EUR, "4500.555");

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value(type.name()))
                .andExpect(jsonPath("$.originalAmount").value(2))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4500.555))
                .andExpect(jsonPath("$.amountCop").value(9001.11));
    }

    @Test
    void rejectsEurMovementWithoutRate() throws Exception {
        Map<String, Object> payload = payload(EXPENSE, "10", EUR, null);

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("tasa"))));
    }

    @Test
    void rejectsUsdMovementWithoutRate() throws Exception {
        Map<String, Object> payload = payload(EXPENSE, "10", USD, null);

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("tasa"))));
    }

    @Test
    void rejectsNonPositiveAmount() throws Exception {
        Map<String, Object> payload = payload(INCOME, "0", COP, null);

        mockMvc.perform(post("/api/movements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("importe"))));
    }

    @Test
    void updatesMovementAndRecomputesCopEquivalent() throws Exception {
        Movement movement = repository.saveAndFlush(new Movement(
                EXPENSE,
                LocalDate.of(2026, 11, 25),
                "Almuerzo",
                new BigDecimal("100.005"),
                COP,
                null,
                new BigDecimal("100.01"), null));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "INCOME");
        payload.put("date", "2026-11-26");
        payload.put("description", "Pago freelance");
        payload.put("originalAmount", "2");
        payload.put("currency", "USD");
        payload.put("exchangeRateCop", "4000.555");

        mockMvc.perform(put("/api/movements/" + movement.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(movement.getId()))
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.description").value("Pago freelance"))
                .andExpect(jsonPath("$.originalAmount").value(2))
                .andExpect(jsonPath("$.exchangeRateCop").value(4000.555))
                .andExpect(jsonPath("$.amountCop").value(8001.11));
    }

    @Test
    void rejectsUpdateOfUnknownMovement() throws Exception {
        Map<String, Object> payload = payload(EXPENSE, "10", COP, null);

        mockMvc.perform(put("/api/movements/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesMovement() throws Exception {
        Movement movement = repository.saveAndFlush(new Movement(
                EXPENSE,
                LocalDate.of(2026, 11, 25),
                "Almuerzo",
                new BigDecimal("10"),
                COP,
                null,
                new BigDecimal("10.00"), null));

        mockMvc.perform(delete("/api/movements/" + movement.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsDeleteOfUnknownMovement() throws Exception {
        mockMvc.perform(delete("/api/movements/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listsStoredMovements() throws Exception {
        repository.save(new Movement(
                EXPENSE,
                LocalDate.of(2026, 11, 25),
                "Almuerzo",
                new BigDecimal("100.005"),
                COP,
                null,
                new BigDecimal("100.01"), null));
        repository.save(new Movement(
                INCOME,
                LocalDate.of(2026, 11, 26),
                "Pago freelance",
                new BigDecimal("2"),
                USD,
                new BigDecimal("4000.555"),
                new BigDecimal("8001.11"), null));

        mockMvc.perform(get("/api/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].description").value("Almuerzo"))
                .andExpect(jsonPath("$[1].description").value("Pago freelance"));
    }

    private Map<String, Object> payload(
            MovementType type,
            String amount,
            MovementCurrency currency,
            String rate) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", type.name());
        payload.put("date", "2026-11-25");
        payload.put("description", "Movimiento de prueba");
        payload.put("originalAmount", amount);
        payload.put("currency", currency.name());
        if (rate != null) {
            payload.put("exchangeRateCop", rate);
        }
        return payload;
    }
}
