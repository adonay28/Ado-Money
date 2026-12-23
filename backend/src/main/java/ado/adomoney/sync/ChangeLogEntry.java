package ado.adomoney.sync;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "sync_change_log")
public class ChangeLogEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seq", columnDefinition = "INTEGER")
    private Long seq;

    @Column(name = "entity", nullable = false, length = 40)
    private String entity;

    @Column(name = "entity_id", nullable = false, length = 36, columnDefinition = "TEXT")
    private String entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "op_type", nullable = false, length = 10)
    private ChangeOperation opType;

    @Column(name = "payload", nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Column(name = "origin_device_id", length = 36, columnDefinition = "TEXT")
    private String originDeviceId;

    @Column(name = "created_at", nullable = false, columnDefinition = "TEXT")
    private String createdAt;

    protected ChangeLogEntry() {
    }

    public ChangeLogEntry(
            String entity,
            String entityId,
            ChangeOperation opType,
            String payload,
            String originDeviceId,
            String createdAt) {
        this.entity = entity;
        this.entityId = entityId;
        this.opType = opType;
        this.payload = payload;
        this.originDeviceId = originDeviceId;
        this.createdAt = createdAt;
    }

    public Long getSeq() {
        return seq;
    }

    public String getEntity() {
        return entity;
    }

    public String getEntityId() {
        return entityId;
    }

    public ChangeOperation getOpType() {
        return opType;
    }

    public String getPayload() {
        return payload;
    }

    public String getOriginDeviceId() {
        return originDeviceId;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
