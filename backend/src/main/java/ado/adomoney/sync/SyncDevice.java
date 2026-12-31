package ado.adomoney.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sync_devices")
public class SyncDevice {

    @Id
    @Column(name = "device_id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String deviceId;

    @Column(name = "device_name", nullable = false, length = 100)
    private String deviceName;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "paired_at", nullable = false, columnDefinition = "TEXT")
    private String pairedAt;

    @Column(name = "last_seen_at", columnDefinition = "TEXT")
    private String lastSeenAt;

    @Column(name = "last_sync_at", columnDefinition = "TEXT")
    private String lastSyncAt;

    @Column(name = "last_pulled_seq", nullable = false)
    private long lastPulledSeq;

    @Column(name = "pending_outbox", nullable = false)
    private int pendingOutbox;

    @Column(name = "app_version", length = 50)
    private String appVersion;

    @Column(name = "revoked_at", columnDefinition = "TEXT")
    private String revokedAt;

    protected SyncDevice() {
    }

    public SyncDevice(String deviceId, String deviceName, String tokenHash, String pairedAt) {
        this.deviceId = deviceId;
        this.deviceName = deviceName;
        this.tokenHash = tokenHash;
        this.pairedAt = pairedAt;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public String getPairedAt() {
        return pairedAt;
    }

    public String getLastSeenAt() {
        return lastSeenAt;
    }

    public String getLastSyncAt() {
        return lastSyncAt;
    }

    public long getLastPulledSeq() {
        return lastPulledSeq;
    }

    public int getPendingOutbox() {
        return pendingOutbox;
    }

    public String getAppVersion() {
        return appVersion;
    }

    public String getRevokedAt() {
        return revokedAt;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public void heartbeat(String seenAt, long pulledSeq, int outboxCount, String version) {
        this.lastSeenAt = seenAt;
        this.lastPulledSeq = Math.max(0, pulledSeq);
        this.pendingOutbox = Math.max(0, outboxCount);
        if (version != null && !version.isBlank()) {
            this.appVersion = version.trim();
        }
    }

    public void markSyncActivity(String seenAt) {
        this.lastSeenAt = seenAt;
        this.lastSyncAt = seenAt;
    }

    public void revoke(String timestamp) {
        this.revokedAt = timestamp;
    }
}
