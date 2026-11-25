package ado.adomoney.period;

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

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PeriodControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PeriodRepository repository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        repository.deleteAll();
    }

    @Test
    void createsFourteenDayPeriodManually() throws Exception {
        mockMvc.perform(post("/api/periods")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("startDate", "2026-11-27"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startDate").value("2026-11-27"))
                .andExpect(jsonPath("$.endDate").value("2026-12-10"));
    }

    @Test
    void rejectsDuplicateStartDate() throws Exception {
        repository.saveAndFlush(new Period(LocalDate.of(2026, 11, 27), LocalDate.of(2026, 12, 10)));

        mockMvc.perform(post("/api/periods")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("startDate", "2026-11-27"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void initialReturnsCurrentPeriod() throws Exception {
        LocalDate today = LocalDate.now();
        Period current = repository.saveAndFlush(
                new Period(today.minusDays(2), today.minusDays(2).plusDays(13)));
        repository.saveAndFlush(new Period(today.plusDays(14), today.plusDays(27)));

        mockMvc.perform(get("/api/periods/initial"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(current.getId()));
    }

    @Test
    void initialReturnsNearestFuturePeriodWhenNoPeriodIsCurrent() throws Exception {
        LocalDate today = LocalDate.now();
        repository.saveAndFlush(new Period(today.minusDays(20), today.minusDays(7)));
        Period future = repository.saveAndFlush(new Period(today.plusDays(5), today.plusDays(18)));

        mockMvc.perform(get("/api/periods/initial"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(future.getId()));
    }

    @Test
    void initialReturnsNoContentWhenNoPeriodExists() throws Exception {
        mockMvc.perform(get("/api/periods/initial"))
                .andExpect(status().isNoContent());
    }
}
