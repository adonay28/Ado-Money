package ado.adomoney.category;

import ado.adomoney.fixedexpense.FixedExpense;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CategoryControllerTest {

    private static final String UNKNOWN_ID = "99999999-9999-9999-9999-999999999999";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository repository;

    @Autowired
    private MovementRepository movementRepository;

    @Autowired
    private FixedExpenseRepository fixedExpenseRepository;

    @Autowired
    private PeriodRepository periodRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        movementRepository.deleteAll();
        fixedExpenseRepository.deleteAll();
        periodRepository.deleteAll();
        repository.deleteAll();
    }

    @Test
    void createsAndListsCategories() throws Exception {
        send(post("/api/categories"), category("  Mascotas  ", "PET"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Mascotas"))
                .andExpect(jsonPath("$.icon").value("PET"))
                .andExpect(jsonPath("$.movementCount").value(0))
                .andExpect(jsonPath("$.fixedExpenseCount").value(0));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Mascotas"));
    }

    @Test
    void rejectsInvalidCategories() throws Exception {
        send(post("/api/categories"), category("   ", "PET"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("nombre"))));
        send(post("/api/categories"), category("x".repeat(41), "PET"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("40 caracteres"))));
        send(post("/api/categories"), category("Mascotas", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("icono"))));
        send(post("/api/categories"), category("Mascotas", "DESCONOCIDO"))
                .andExpect(status().isBadRequest());

        assertEquals(0, repository.count());
    }

    @Test
    void rejectsDuplicateNamesIgnoringCase() throws Exception {
        save("Álbumes", CategoryIcon.TAG);
        Category other = save("Otros", CategoryIcon.OTHER);

        send(post("/api/categories"), category("álbumes", "TAG"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Ya existe")));
        send(put("/api/categories/" + other.getId()), category("ÁLBUMES", "OTHER"))
                .andExpect(status().isConflict());
    }

    @Test
    void updatesCategoryKeepingItsRecords() throws Exception {
        Category category = save("Otros", CategoryIcon.OTHER);
        Movement movement = saveMovement(category.getId());

        send(put("/api/categories/" + category.getId()), category("OTROS", "GIFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(category.getId()))
                .andExpect(jsonPath("$.name").value("OTROS"))
                .andExpect(jsonPath("$.icon").value("GIFT"))
                .andExpect(jsonPath("$.movementCount").value(1));

        assertEquals(category.getId(), reload(movement).getCategoryId());
    }

    @Test
    void rejectsUnknownCategoryIds() throws Exception {
        send(put("/api/categories/" + UNKNOWN_ID), category("Otros", "OTHER"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/categories/" + UNKNOWN_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingCategoryInUseOnlyClearsItFromItsRecords() throws Exception {
        Category deleted = save("Vivienda", CategoryIcon.HOME);
        Category kept = save("Otros", CategoryIcon.OTHER);
        Movement first = saveMovement(deleted.getId());
        Movement second = saveMovement(deleted.getId());
        Movement unrelated = saveMovement(kept.getId());
        FixedExpense fixedExpense = new FixedExpense(
                "Arriendo", new BigDecimal("59.123456"), MovementCurrency.EUR);
        fixedExpense.assignCategory(deleted.getId());
        fixedExpenseRepository.saveAndFlush(fixedExpense);

        mockMvc.perform(get("/api/categories"))
                .andExpect(jsonPath("$[0].movementCount").value(2))
                .andExpect(jsonPath("$[0].fixedExpenseCount").value(1))
                .andExpect(jsonPath("$[1].movementCount").value(1))
                .andExpect(jsonPath("$[1].fixedExpenseCount").value(0));

        mockMvc.perform(delete("/api/categories/" + deleted.getId()))
                .andExpect(status().isNoContent());

        assertEquals(3, movementRepository.count());
        for (Movement movement : new Movement[]{first, second}) {
            Movement stored = reload(movement);
            assertNull(stored.getCategoryId());
            assertEquals("Compra", stored.getDescription());
            assertEquals(MovementCurrency.USD, stored.getCurrency());
            assertAmount("12.345678", stored.getOriginalAmount());
            assertAmount("4012.123456", stored.getExchangeRateCop());
            assertAmount("49532.38", stored.getAmountCop());
        }
        assertEquals(kept.getId(), reload(unrelated).getCategoryId());

        FixedExpense storedExpense = fixedExpenseRepository.findById(fixedExpense.getId()).orElseThrow();
        assertNull(storedExpense.getCategoryId());
        assertEquals(MovementCurrency.EUR, storedExpense.getCurrency());
        assertAmount("59.123456", storedExpense.getOriginalAmount());
    }

    @Test
    void movementCategoryIsOptionalAndEditable() throws Exception {
        Category category = save("Trabajo", CategoryIcon.WORK);

        send(post("/api/movements"), movement(null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(nullValue()));
        String id = movementRepository.findAll().getFirst().getId();

        send(put("/api/movements/" + id), movement(category.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(category.getId()));
        mockMvc.perform(get("/api/movements"))
                .andExpect(jsonPath("$[0].categoryId").value(category.getId()));

        send(put("/api/movements/" + id), movement(null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(nullValue()));
    }

    @Test
    void rejectsRecordsWithUnknownCategory() throws Exception {
        send(post("/api/movements"), movement(UNKNOWN_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString("categoría")));
        send(post("/api/fixed-expenses"), fixedExpense(UNKNOWN_ID))
                .andExpect(status().isNotFound());

        assertEquals(0, movementRepository.count());
        assertEquals(0, fixedExpenseRepository.count());
    }

    @Test
    void appliedFixedExpenseInheritsItsCategory() throws Exception {
        Category category = save("Vivienda", CategoryIcon.HOME);
        Period period = periodRepository.saveAndFlush(
                new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));

        send(post("/api/fixed-expenses"), fixedExpense(null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(nullValue()));
        String id = fixedExpenseRepository.findAll().getFirst().getId();
        send(put("/api/fixed-expenses/" + id), fixedExpense(category.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryId").value(category.getId()));

        send(post("/api/fixed-expenses/" + id + "/apply"), Map.of("periodId", period.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryId").value(category.getId()));
        mockMvc.perform(get("/api/plan").param("periodId", period.getId()))
                .andExpect(jsonPath("$.movements[0].categoryId").value(category.getId()));
    }

    private ResultActions send(
            MockHttpServletRequestBuilder request,
            Map<String, Object> body) throws Exception {
        return mockMvc.perform(request
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private Category save(String name, CategoryIcon icon) {
        return repository.saveAndFlush(new Category(name, icon));
    }

    private Movement saveMovement(String categoryId) {
        Movement movement = new Movement(
                MovementType.EXPENSE, null, "Compra", new BigDecimal("12.345678"),
                MovementCurrency.USD, new BigDecimal("4012.123456"), new BigDecimal("49532.38"), null);
        movement.assignCategory(categoryId);
        return movementRepository.saveAndFlush(movement);
    }

    private Movement reload(Movement movement) {
        return movementRepository.findById(movement.getId()).orElseThrow();
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), () -> expected + " ≠ " + actual);
    }

    private Map<String, Object> category(String name, String icon) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", name);
        payload.put("icon", icon);
        return payload;
    }

    private Map<String, Object> fixedExpense(String categoryId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("description", "Arriendo");
        payload.put("originalAmount", "1500000");
        payload.put("currency", "COP");
        payload.put("categoryId", categoryId);
        return payload;
    }

    private Map<String, Object> movement(String categoryId) {
        Map<String, Object> payload = fixedExpense(categoryId);
        payload.put("type", "EXPENSE");
        return payload;
    }
}
