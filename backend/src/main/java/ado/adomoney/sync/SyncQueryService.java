package ado.adomoney.sync;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
public class SyncQueryService {

    private final ChangeLogRepository repository;
    private final ObjectMapper objectMapper;

    public SyncQueryService(ChangeLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public SyncContracts.ChangesResponse changes(long since, int requestedLimit) {
        if (since < 0) {
            throw new IllegalArgumentException("since no puede ser negativo");
        }
        int limit = Math.max(1, Math.min(requestedLimit, 500));
        List<ChangeLogEntry> fetched = repository.findBySeqGreaterThanOrderBySeqAsc(
                since, PageRequest.of(0, limit + 1));
        boolean hasMore = fetched.size() > limit;
        List<ChangeLogEntry> page = hasMore ? fetched.subList(0, limit) : fetched;
        List<SyncContracts.ChangeResponse> changes = page.stream()
                .map(entry -> new SyncContracts.ChangeResponse(
                        entry.getSeq(),
                        entry.getEntity(),
                        entry.getEntityId(),
                        entry.getOpType(),
                        objectMapper.readTree(entry.getPayload()),
                        entry.getOriginDeviceId(),
                        entry.getCreatedAt()))
                .toList();
        long nextSeq = page.isEmpty() ? since : page.get(page.size() - 1).getSeq();
        return new SyncContracts.ChangesResponse(changes, nextSeq, hasMore);
    }
}
