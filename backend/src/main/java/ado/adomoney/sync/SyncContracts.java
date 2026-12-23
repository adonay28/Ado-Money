package ado.adomoney.sync;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

import java.util.List;

public final class SyncContracts {

    private SyncContracts() {
    }

    public record PairingSessionResponse(
            String pairingToken,
            String expiresAt,
            String qrPayload) {
    }

    public record PairRequest(
            @NotBlank(message = "El token de emparejamiento es obligatorio") String pairingToken,
            @NotBlank(message = "El nombre del dispositivo es obligatorio") String deviceName,
            String appVersion) {
    }

    public record PairResponse(
            String deviceId,
            String deviceToken,
            String hostId,
            String apiPath) {
    }

    public record PushRequest(
            @NotBlank(message = "El dispositivo es obligatorio") String deviceId,
            @NotEmpty(message = "Debe incluir al menos una operación") List<@Valid PushOperation> operations) {
    }

    public record PushOperation(
            @NotBlank(message = "opId es obligatorio") String opId,
            @NotBlank(message = "entity es obligatoria") String entity,
            @NotBlank(message = "opType es obligatorio") String opType,
            @NotBlank(message = "clientTs es obligatorio") String clientTs,
            @NotNull(message = "payload es obligatorio") JsonNode payload) {
    }

    public record PushResult(
            String opId,
            PushStatus status,
            Long changeSeq,
            String message) {
    }

    public record PushResponse(List<PushResult> results) {
    }

    public record ChangeResponse(
            long seq,
            String entity,
            String entityId,
            ChangeOperation opType,
            JsonNode payload,
            String originDeviceId,
            String createdAt) {
    }

    public record ChangesResponse(
            List<ChangeResponse> changes,
            long nextSeq,
            boolean hasMore) {
    }

    public record HeartbeatRequest(
            @NotBlank(message = "El dispositivo es obligatorio") String deviceId,
            @Min(value = 0, message = "La secuencia no puede ser negativa") long lastPulledSeq,
            @Min(value = 0, message = "El outbox no puede ser negativo") int pendingOutbox,
            String appVersion) {
    }

    public record DeviceStatus(
            String deviceId,
            String deviceName,
            boolean connected,
            String lastSeenAt,
            String lastSyncAt,
            long lastPulledSeq,
            int pendingOutbox,
            String appVersion) {
    }

    public record SyncStatusResponse(
            String hostId,
            int port,
            String mdnsService,
            boolean mdnsAdvertising,
            List<String> lanUrls,
            List<DeviceStatus> devices) {
    }
}
