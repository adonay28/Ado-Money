package ado.adomoney.debt;

import ado.adomoney.movement.MovementCurrency;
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
class DebtControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DebtRepository repository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        repository.deleteAll();
    }

    @Test
    void createsAndListsDebts() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                payload("Tarjeta", "3500000.005", "COP"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Tarjeta"))
                .andExpect(jsonPath("$.originalAmount").value(3500000.005))
                .andExpect(jsonPath("$.currency").value("COP"));

        Map<String, Object> usdPayload = payload("Préstamo", "500", "USD");
        usdPayload.put("exchangeRateCop", "4000");

        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(usdPayload)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/debts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].description").value("Tarjeta"))
                .andExpect(jsonPath("$[1].description").value("Préstamo"));
    }

    @Test
    void trimsDescriptionWhenCreating() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                payload("  Tarjeta  ", "10", "COP"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Tarjeta"));
    }

    @Test
    void rejectsBlankDescription() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("   ", "10", "COP"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("descripción"))));
    }

    @Test
    void rejectsNonPositiveAmount() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Tarjeta", "0", "COP"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("importe"))));
    }

    @Test
    void storesCopDebtWithTwoDecimalCopEquivalent() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                payload("Tarjeta", "1500000.005", "COP"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.exchangeRateCop").value(nullValue()))
                .andExpect(jsonPath("$.amountCop").value(1500000.01));
    }

    @Test
    void storesUsdDebtWithCapturedRate() throws Exception {
        Map<String, Object> payload = payload("Préstamo", "30", "USD");
        payload.put("exchangeRateCop", "4000.555");

        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalAmount").value(30))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4000.555))
                .andExpect(jsonPath("$.amountCop").value(120016.65));
    }

    @Test
    void storesEurDebtWithCapturedRate() throws Exception {
        Map<String, Object> payload = payload("Préstamo", "30", "EUR");
        payload.put("exchangeRateCop", "4500.555");

        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.originalAmount").value(30))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4500.555))
                .andExpect(jsonPath("$.amountCop").value(135016.65));
    }

    @Test
    void rejectsEurDebtWithoutRate() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Préstamo", "30", "EUR"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("tasa"))));
    }

    @Test
    void rejectsUsdDebtWithoutRate() throws Exception {
        mockMvc.perform(post("/api/debts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Préstamo", "30", "USD"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("tasa"))));
    }

    @Test
    void updatesDebtAndRecalculatesCopEquivalent() throws Exception {
        Debt debt = repository.saveAndFlush(new Debt(
                "Tarjeta",
                new BigDecimal("10"),
                MovementCurrency.COP,
                null,
                new BigDecimal("10.00")));

        Map<String, Object> payload = payload("Préstamo", "20", "USD");
        payload.put("exchangeRateCop", "4000");

        mockMvc.perform(put("/api/debts/" + debt.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(debt.getId()))
                .andExpect(jsonPath("$.description").value("Préstamo"))
                .andExpect(jsonPath("$.originalAmount").value(20))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.exchangeRateCop").value(4000))
                .andExpect(jsonPath("$.amountCop").value(80000));
    }

    @Test
    void rejectsUpdateOfUnknownDebt() throws Exception {
        mockMvc.perform(put("/api/debts/999999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload("Tarjeta", "10", "COP"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesDebt() throws Exception {
        Debt debt = repository.saveAndFlush(new Debt(
                "Tarjeta",
                new BigDecimal("10"),
                MovementCurrency.COP,
                null,
                new BigDecimal("10.00")));

        mockMvc.perform(delete("/api/debts/" + debt.getId()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/debts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rejectsDeleteOfUnknownDebt() throws Exception {
        mockMvc.perform(delete("/api/debts/999999"))
                .andExpect(status().isNotFound());
    }

    private Map<String, Object> payload(String description, String amount, String currency) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("description", description);
        payload.put("originalAmount", amount);
        payload.put("currency", currency);
        return payload;
    }
}
