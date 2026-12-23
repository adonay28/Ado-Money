package ado.adomoney.sync;

import ado.adomoney.persistence.SyncEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

@Service
public class ChangeLogService {

    private final ChangeLogRepository repository;
    private final SyncSnapshotMapper snapshotMapper;
    private final ObjectMapper objectMapper;

    public ChangeLogService(
            ChangeLogRepository repository,
            SyncSnapshotMapper snapshotMapper,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.snapshotMapper = snapshotMapper;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ChangeLogEntry recordLocal(String entityType, SyncEntity entity, ChangeOperation operation) {
        return record(entityType, entity, operation, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ChangeLogEntry record(
            String entityType,
            SyncEntity entity,
            ChangeOperation operation,
            String originDeviceId) {
        String payload = objectMapper.writeValueAsString(snapshotMapper.toSnapshot(entityType, entity));
        ChangeLogEntry entry = new ChangeLogEntry(
                entityType,
                entity.getId(),
                operation,
                payload,
                originDeviceId,
                Instant.now().toString());
        return repository.saveAndFlush(entry);
    }
}
