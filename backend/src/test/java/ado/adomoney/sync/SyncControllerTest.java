package ado.adomoney.sync;

import ado.adomoney.debt.DebtRepository;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.CreateMovementRequest;
import ado.adomoney.movement.MovementCurrency;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.movement.MovementService;
import ado.adomoney.movement.MovementType;
import ado.adomoney.period.CreatePeriodRequest;
import ado.adomoney.period.PeriodRepository;
import ado.adomoney.period.PeriodResponse;
import ado.adomoney.period.PeriodService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SyncControllerTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private SyncAuthenticationFilter authenticationFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MovementRepository movementRepository;

    @Autowired
    private PeriodRepository periodRepository;

    @Autowired
    private FixedExpenseRepository fixedExpenseRepository;

    @Autowired
    private DebtRepository debtRepository;

    @Autowired
    private ChangeLogRepository changeLogRepository;

    @Autowired
    private SyncOperationRepository operationRepository;

    @Autowired
    private SyncDeviceRepository deviceRepository;

    @Autowired
    private PeriodService periodService;

    @Autowired
    private MovementService movementService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(authenticationFilter)
                .build();
        operationRepository.deleteAll();
        changeLogRepository.deleteAll();
        deviceRepository.deleteAll();
        movementRepository.deleteAll();
        periodRepository.deleteAll();
        fixedExpenseRepository.deleteAll();
        debtRepository.deleteAll();
    }

    @Test
    void pairsPushesIdempotentlyPullsAndReportsHeartbeat() throws Exception {
        SyncContracts.PairResponse device = pairDevice();
        PeriodResponse period = periodService.create(
                new CreatePeriodRequest(LocalDate.of(2026, 11, 27)));
        String operationId = UUID.randomUUID().toString();
        String movementId = UUID.randomUUID().toString();
        Map<String, Object> push = movementPush(operationId, movementId, period.id(), "2026-12-23T15:00:00Z");
        String body = withDevice(push, device.deviceId());

        mockMvc.perform(post("/api/sync/push")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.50");
                            return request;
                        })
                        .header("Authorization", "Bearer " + device.deviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("APPLIED"))
                .andExpect(jsonPath("$.results[0].changeSeq").isNumber());

        assertEquals(1, movementRepository.count());
        assertEquals(0, movementRepository.findById(movementId).orElseThrow().getAmountCop()
                .compareTo(new BigDecimal("99450.00")));
        long changesAfterFirstPush = changeLogRepository.count();

        // La misma petición tras perder el ACK no crea otra entidad ni otro cambio.
        mockMvc.perform(post("/api/sync/push")
                        .header("Authorization", "Bearer " + device.deviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("DUPLICATE"));

        assertEquals(1, movementRepository.count());
        assertEquals(changesAfterFirstPush, changeLogRepository.count());

        MvcResult changesResult = mockMvc.perform(get("/api/sync/changes")
                        .param("deviceId", device.deviceId())
                        .param("since", "0")
                        .header("Authorization", "Bearer " + device.deviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(2))
                .andExpect(jsonPath("$.changes[1].entity").value("movement"))
                .andExpect(jsonPath("$.changes[1].payload.originalAmount").value("25.50"))
                .andExpect(jsonPath("$.hasMore").value(false))
                .andReturn();
        SyncContracts.ChangesResponse changes = objectMapper.readValue(
                changesResult.getResponse().getContentAsString(), SyncContracts.ChangesResponse.class);
        assertTrue(changes.nextSeq() > 0);

        Map<String, Object> heartbeat = new LinkedHashMap<>();
        heartbeat.put("deviceId", device.deviceId());
        heartbeat.put("lastPulledSeq", changes.nextSeq());
        heartbeat.put("pendingOutbox", 0);
        heartbeat.put("appVersion", "0.1.0");
        mockMvc.perform(post("/api/sync/heartbeat")
                        .header("Authorization", "Bearer " + device.deviceToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(heartbeat)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/sync/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.devices.length()").value(1))
                .andExpect(jsonPath("$.devices[0].deviceName").value("Teléfono de prueba"))
                .andExpect(jsonPath("$.devices[0].connected").value(true))
                .andExpect(jsonPath("$.devices[0].lastPulledSeq").value(changes.nextSeq()))
                .andExpect(jsonPath("$.devices[0].pendingOutbox").value(0));
    }

    @Test
    void rejectsStaleUpdatesAndEmitsDeleteTombstones() throws Exception {
        SyncContracts.PairResponse device = pairDevice();
        PeriodResponse period = periodService.create(
                new CreatePeriodRequest(LocalDate.of(2026, 11, 27)));
        String movementId = UUID.randomUUID().toString();
        String createBody = withDevice(movementPush(
                UUID.randomUUID().toString(), movementId, period.id(), "2026-12-23T15:00:00Z"),
                device.deviceId());
        push(device, createBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("APPLIED"));

        Map<String, Object> staleOperation = movementPush(
                UUID.randomUUID().toString(), movementId, period.id(), "2026-12-23T14:59:00Z");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> operations = (List<Map<String, Object>>) staleOperation.get("operations");
        Map<String, Object> operation = operations.get(0);
        operation.put("opType", "update");
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) operation.get("payload");
        payload.put("description", "Actualización antigua");

        push(device, withDevice(staleOperation, device.deviceId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].status").value("STALE"));
        assertEquals("Almuerzo", movementRepository.findById(movementId).orElseThrow().getDescription());

        long since = changeLogRepository.findAll().stream()
                .mapToLong(ChangeLogEntry::getSeq)
                .max()
                .orElseThrow();
        movementService.delete(movementId);

        assertTrue(movementRepository.findById(movementId).orElseThrow().isDeleted());
        assertTrue(movementService.list().isEmpty());
        mockMvc.perform(get("/api/sync/changes")
                        .param("deviceId", device.deviceId())
                        .param("since", Long.toString(since))
                        .header("Authorization", "Bearer " + device.deviceToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.changes.length()").value(1))
                .andExpect(jsonPath("$.changes[0].opType").value("DELETE"))
                .andExpect(jsonPath("$.changes[0].payload.deletedAt").isNotEmpty());
    }

    @Test
    void enforcesTokensSingleUsePairingAndLanBoundaries() throws Exception {
        SyncContracts.PairResponse device = pairDevice();
        PeriodResponse period = periodService.create(
                new CreatePeriodRequest(LocalDate.of(2026, 11, 27)));
        String body = withDevice(movementPush(
                UUID.randomUUID().toString(), UUID.randomUUID().toString(), period.id(), "2026-12-23T15:00:00Z"),
                device.deviceId());

        mockMvc.perform(post("/api/sync/push")
                        .header("Authorization", "Bearer invalid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/movements")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.50");
                            return request;
                        }))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sync/status")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.50");
                            return request;
                        }))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/sync/devices/" + device.deviceId()))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/sync/changes")
                        .param("deviceId", device.deviceId())
                        .header("Authorization", "Bearer " + device.deviceToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acceptsLocalViteOriginOnAnyDevelopmentPort() throws Exception {
        mockMvc.perform(post("/api/sync/pairing-sessions")
                        .header("Origin", "http://localhost:5176"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.qrPayload").isNotEmpty());
    }

    @Test
    void pairingTokenCannotBeReused() throws Exception {
        MvcResult sessionResult = mockMvc.perform(post("/api/sync/pairing-sessions"))
                .andExpect(status().isOk())
                .andReturn();
        SyncContracts.PairingSessionResponse session = objectMapper.readValue(
                sessionResult.getResponse().getContentAsString(), SyncContracts.PairingSessionResponse.class);
        Map<String, Object> request = Map.of("pairingToken", session.pairingToken(), "deviceName", "Android");
        String body = objectMapper.writeValueAsString(request);

        mockMvc.perform(post("/api/sync/pair")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/sync/pair")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private SyncContracts.PairResponse pairDevice() throws Exception {
        MvcResult sessionResult = mockMvc.perform(post("/api/sync/pairing-sessions"))
                .andExpect(status().isOk())
                .andReturn();
        SyncContracts.PairingSessionResponse session = objectMapper.readValue(
                sessionResult.getResponse().getContentAsString(), SyncContracts.PairingSessionResponse.class);
        assertNotNull(session.qrPayload());
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("pairingToken", session.pairingToken());
        request.put("deviceName", "Teléfono de prueba");
        request.put("appVersion", "0.1.0");
        MvcResult pairResult = mockMvc.perform(post("/api/sync/pair")
                        .with(servletRequest -> {
                            servletRequest.setRemoteAddr("192.168.1.50");
                            return servletRequest;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readValue(
                pairResult.getResponse().getContentAsString(), SyncContracts.PairResponse.class);
    }

    private org.springframework.test.web.servlet.ResultActions push(
            SyncContracts.PairResponse device,
            String body) throws Exception {
        return mockMvc.perform(post("/api/sync/push")
                .header("Authorization", "Bearer " + device.deviceToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private Map<String, Object> movementPush(
            String operationId,
            String movementId,
            String periodId,
            String clientTimestamp) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", movementId);
        payload.put("type", "EXPENSE");
        payload.put("description", "Almuerzo");
        payload.put("originalAmount", "25.50");
        payload.put("currency", "USD");
        payload.put("exchangeRateCop", "3900");
        payload.put("periodId", periodId);

        Map<String, Object> operation = new LinkedHashMap<>();
        operation.put("opId", operationId);
        operation.put("entity", "movement");
        operation.put("opType", "create");
        operation.put("clientTs", clientTimestamp);
        operation.put("payload", payload);

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("deviceId", "");
        request.put("operations", List.of(operation));
        // El dispositivo se rellena al serializar mediante el token en la petición real.
        return request;
    }

    @SuppressWarnings("unchecked")
    private String withDevice(Map<String, Object> request, String deviceId) {
        request.put("deviceId", deviceId);
        return objectMapper.writeValueAsString(request);
    }
}
