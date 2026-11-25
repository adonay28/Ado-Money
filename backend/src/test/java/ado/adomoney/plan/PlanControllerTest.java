package ado.adomoney.plan;

import ado.adomoney.movement.Movement;
import ado.adomoney.movement.MovementCurrency;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.movement.MovementType;
import ado.adomoney.period.Period;
import ado.adomoney.period.PeriodRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PlanControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private PeriodRepository periodRepository;

    @Autowired
    private MovementRepository movementRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        movementRepository.deleteAll();
        periodRepository.deleteAll();
    }

    @Test
    void planSumsOnlyMovementsInsideThePeriod() throws Exception {
        LocalDate today = LocalDate.now();
        Period period = periodRepository.saveAndFlush(
                new Period(today.minusDays(2), today.minusDays(2).plusDays(13)));
        Period otherPeriod = periodRepository.saveAndFlush(
                new Period(today.plusDays(20), today.plusDays(33)));

        movementRepository.saveAndFlush(new Movement(
                MovementType.INCOME, null, "Pago", new BigDecimal("100.005"),
                MovementCurrency.COP, null, new BigDecimal("100.01"), period.getId()));
        movementRepository.saveAndFlush(new Movement(
                MovementType.EXPENSE, null, "Compra", new BigDecimal("40.01"),
                MovementCurrency.COP, null, new BigDecimal("40.01"), period.getId()));
        movementRepository.saveAndFlush(new Movement(
                MovementType.EXPENSE, null, "Otra quincena", new BigDecimal("999.99"),
                MovementCurrency.COP, null, new BigDecimal("999.99"), otherPeriod.getId()));

        mockMvc.perform(get("/api/plan").param("periodId", period.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodId").value(period.getId()))
                .andExpect(jsonPath("$.incomeCop").value(100.01))
                .andExpect(jsonPath("$.expensesCop").value(40.01))
                .andExpect(jsonPath("$.balanceCop").value(60.00))
                .andExpect(jsonPath("$.movements.length()").value(2));
    }

    @Test
    void planReturnsNotFoundForUnknownPeriod() throws Exception {
        mockMvc.perform(get("/api/plan").param("periodId", "999999"))
                .andExpect(status().isNotFound());
    }
}
