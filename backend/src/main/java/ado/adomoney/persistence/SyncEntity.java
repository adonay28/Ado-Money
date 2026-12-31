package ado.adomoney.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

import java.time.Instant;
import java.util.UUID;

@MappedSuperclass
public abstract class SyncEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String id;

    @Column(name = "created_at", nullable = false, columnDefinition = "TEXT")
    private String createdAt;

    @Column(name = "updated_at", nullable = false, columnDefinition = "TEXT")
    private String updatedAt;

    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "deleted_at", columnDefinition = "TEXT")
    private String deletedAt;

    @Column(name = "last_op_id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String lastOpId;

    protected SyncEntity() {
        this(null);
    }

    protected SyncEntity(String id) {
        String operationId = UUID.randomUUID().toString();
        String now = Instant.now().toString();
        this.id = id == null ? UUID.randomUUID().toString() : id;
        this.createdAt = now;
        this.updatedAt = now;
        this.version = 1;
        this.lastOpId = operationId;
    }

    public String getId() {
        return id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }

    public String getDeletedAt() {
        return deletedAt;
    }

    public String getLastOpId() {
        return lastOpId;
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public void markUpdated() {
        applyRemoteMutation(Instant.now().toString(), UUID.randomUUID().toString());
    }

    public void markDeleted() {
        markUpdated();
        this.deletedAt = this.updatedAt;
    }

    public void initializeFromSync(String clientTimestamp, String operationId) {
        this.createdAt = clientTimestamp;
        this.updatedAt = clientTimestamp;
        this.version = 1;
        this.deletedAt = null;
        this.lastOpId = operationId;
    }

    public void applyRemoteMutation(String clientTimestamp, String operationId) {
        this.updatedAt = clientTimestamp;
        this.version++;
        this.deletedAt = null;
        this.lastOpId = operationId;
    }

    public void applyRemoteDelete(String clientTimestamp, String operationId) {
        applyRemoteMutation(clientTimestamp, operationId);
        this.deletedAt = clientTimestamp;
    }
}
