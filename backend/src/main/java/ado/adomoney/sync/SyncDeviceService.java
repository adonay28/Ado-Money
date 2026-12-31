package ado.adomoney.sync;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SyncDeviceService {

    private static final Duration CONNECTED_WINDOW = Duration.ofSeconds(90);

    private final SyncDeviceRepository repository;
    private final PairingSessionService pairingSessionService;
    private final SyncHostService hostService;
    private final MdnsState mdnsState;

    public SyncDeviceService(
            SyncDeviceRepository repository,
            PairingSessionService pairingSessionService,
            SyncHostService hostService,
            MdnsState mdnsState) {
        this.repository = repository;
        this.pairingSessionService = pairingSessionService;
        this.hostService = hostService;
        this.mdnsState = mdnsState;
    }

    @Transactional
    public SyncContracts.PairResponse pair(SyncContracts.PairRequest request) {
        pairingSessionService.consume(request.pairingToken());
        String deviceId = UUID.randomUUID().toString();
        String deviceToken = UUID.randomUUID() + UUID.randomUUID().toString();
        String now = Instant.now().toString();
        SyncDevice device = new SyncDevice(
                deviceId,
                request.deviceName().trim(),
                SyncSecurity.sha256(deviceToken),
                now);
        device.heartbeat(now, 0, 0, request.appVersion());
        repository.saveAndFlush(device);
        return new SyncContracts.PairResponse(deviceId, deviceToken, hostService.getHostId(), "/api/sync");
    }

    public Optional<SyncDevice> authenticate(String deviceToken) {
        if (deviceToken == null || deviceToken.isBlank()) {
            return Optional.empty();
        }
        return repository.findByTokenHashAndRevokedAtIsNull(SyncSecurity.sha256(deviceToken));
    }

    @Transactional
    public void heartbeat(String deviceId, SyncContracts.HeartbeatRequest request) {
        SyncDevice device = activeDevice(deviceId);
        device.heartbeat(
                Instant.now().toString(),
                request.lastPulledSeq(),
                request.pendingOutbox(),
                request.appVersion());
        repository.saveAndFlush(device);
    }

    @Transactional
    public void markSyncActivity(String deviceId) {
        SyncDevice device = activeDevice(deviceId);
        device.markSyncActivity(Instant.now().toString());
        repository.saveAndFlush(device);
    }

    @Transactional
    public void revoke(String deviceId) {
        SyncDevice device = activeDevice(deviceId);
        device.revoke(Instant.now().toString());
        repository.saveAndFlush(device);
    }

    @Transactional(readOnly = true)
    public SyncContracts.SyncStatusResponse status() {
        Instant now = Instant.now();
        List<SyncContracts.DeviceStatus> devices = repository.findAllByRevokedAtIsNullOrderByDeviceNameAsc()
                .stream()
                .map(device -> new SyncContracts.DeviceStatus(
                        device.getDeviceId(),
                        device.getDeviceName(),
                        isConnected(device, now),
                        device.getLastSeenAt(),
                        device.getLastSyncAt(),
                        device.getLastPulledSeq(),
                        device.getPendingOutbox(),
                        device.getAppVersion()))
                .toList();
        return new SyncContracts.SyncStatusResponse(
                hostService.getHostId(),
                hostService.getPort(),
                MdnsState.SERVICE_TYPE,
                mdnsState.isAdvertising(),
                hostService.lanUrls(),
                devices);
    }

    private SyncDevice activeDevice(String deviceId) {
        return repository.findByDeviceIdAndRevokedAtIsNull(deviceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dispositivo no emparejado"));
    }

    private boolean isConnected(SyncDevice device, Instant now) {
        if (device.getLastSeenAt() == null) {
            return false;
        }
        try {
            Instant lastSeen = Instant.parse(device.getLastSeenAt());
            return !lastSeen.isBefore(now.minus(CONNECTED_WINDOW)) && !lastSeen.isAfter(now.plusSeconds(30));
        } catch (RuntimeException exception) {
            return false;
        }
    }
}
