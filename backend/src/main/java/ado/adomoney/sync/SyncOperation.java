package ado.adomoney.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sync_operations")
public class SyncOperation {

    @Id
    @Column(name = "op_id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String opId;

    @Column(name = "device_id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String deviceId;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Column(name = "response_json", nullable = false, columnDefinition = "TEXT")
    private String responseJson;

    @Column(name = "created_at", nullable = false, columnDefinition = "TEXT")
    private String createdAt;

    protected SyncOperation() {
    }

    public SyncOperation(String opId, String deviceId, String requestHash, String responseJson, String createdAt) {
        this.opId = opId;
        this.deviceId = deviceId;
        this.requestHash = requestHash;
        this.responseJson = responseJson;
        this.createdAt = createdAt;
    }

    public String getOpId() {
        return opId;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public String getResponseJson() {
        return responseJson;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
