package ado.adomoney.sync;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sync")
public class SyncController {

    private final SyncHostService hostService;
    private final SyncDeviceService deviceService;
    private final SyncPushService pushService;
    private final SyncQueryService queryService;

    public SyncController(
            SyncHostService hostService,
            SyncDeviceService deviceService,
            SyncPushService pushService,
            SyncQueryService queryService) {
        this.hostService = hostService;
        this.deviceService = deviceService;
        this.pushService = pushService;
        this.queryService = queryService;
    }

    @PostMapping("/pairing-sessions")
    public SyncContracts.PairingSessionResponse createPairingSession() {
        return hostService.createPairingSession();
    }

    @PostMapping("/pair")
    public SyncContracts.PairResponse pair(@Valid @RequestBody SyncContracts.PairRequest request) {
        return deviceService.pair(request);
    }

    @PostMapping("/push")
    public SyncContracts.PushResponse push(
            @RequestAttribute(SyncAuthenticationFilter.DEVICE_ATTRIBUTE) String authenticatedDeviceId,
            @Valid @RequestBody SyncContracts.PushRequest request) {
        requireSameDevice(authenticatedDeviceId, request.deviceId());
        return pushService.push(authenticatedDeviceId, request);
    }

    @GetMapping("/changes")
    public SyncContracts.ChangesResponse changes(
            @RequestAttribute(SyncAuthenticationFilter.DEVICE_ATTRIBUTE) String authenticatedDeviceId,
            @RequestParam String deviceId,
            @RequestParam(defaultValue = "0") long since,
            @RequestParam(defaultValue = "200") int limit) {
        requireSameDevice(authenticatedDeviceId, deviceId);
        deviceService.markSyncActivity(deviceId);
        return queryService.changes(since, limit);
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> heartbeat(
            @RequestAttribute(SyncAuthenticationFilter.DEVICE_ATTRIBUTE) String authenticatedDeviceId,
            @Valid @RequestBody SyncContracts.HeartbeatRequest request) {
        requireSameDevice(authenticatedDeviceId, request.deviceId());
        deviceService.heartbeat(authenticatedDeviceId, request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/status")
    public SyncContracts.SyncStatusResponse status() {
        return deviceService.status();
    }

    @DeleteMapping("/devices/{deviceId}")
    public ResponseEntity<Void> revoke(@PathVariable String deviceId) {
        deviceService.revoke(deviceId);
        return ResponseEntity.noContent().build();
    }

    private void requireSameDevice(String authenticatedDeviceId, String requestedDeviceId) {
        if (!authenticatedDeviceId.equals(requestedDeviceId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El dispositivo no coincide con el token");
        }
    }
}
