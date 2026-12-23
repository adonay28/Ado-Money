package ado.adomoney.movement;

import ado.adomoney.period.PeriodRepository;
import ado.adomoney.plan.PeriodNotFoundException;
import ado.adomoney.sync.ChangeLogService;
import ado.adomoney.sync.ChangeOperation;
import ado.adomoney.sync.SyncEntityTypes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class MovementService {

    private final MovementRepository repository;
    private final PeriodRepository periodRepository;
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;

    public MovementService(
            MovementRepository repository,
            PeriodRepository periodRepository,
            MovementConversionService conversionService,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.periodRepository = periodRepository;
        this.conversionService = conversionService;
        this.changeLogService = changeLogService;
    }

    @Transactional
    public MovementResponse create(CreateMovementRequest request) {
        validatePeriod(request.periodId());
        BigDecimal amountCop = convert(request);

        Movement movement = new Movement(
                request.type(),
                request.date(),
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                amountCop,
                request.periodId());

        Movement saved = repository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public MovementResponse update(String id, CreateMovementRequest request) {
        Movement movement = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new MovementNotFoundException(id));
        validatePeriod(request.periodId());

        movement.update(
                request.type(),
                request.date(),
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                convert(request),
                request.periodId());
        movement.markUpdated();

        Movement saved = repository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public void delete(String id) {
        Movement movement = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new MovementNotFoundException(id));
        movement.markDeleted();
        Movement saved = repository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.DELETE);
    }

    @Transactional(readOnly = true)
    public List<MovementResponse> list() {
        return repository.findByDeletedAtIsNullOrderByCreatedAtAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    private void validatePeriod(String periodId) {
        if (periodId != null && !periodRepository.existsByIdAndDeletedAtIsNull(periodId)) {
            throw new PeriodNotFoundException(periodId);
        }
    }

    private BigDecimal convert(CreateMovementRequest request) {
        return conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCop());
    }

    private BigDecimal storedRate(CreateMovementRequest request) {
        return request.currency().requiresCopRate()
                ? request.exchangeRateCop()
                : null;
    }

    private MovementResponse toResponse(Movement movement) {
        return new MovementResponse(
                movement.getId(),
                movement.getType(),
                movement.getDate(),
                movement.getDescription(),
                movement.getOriginalAmount(),
                movement.getCurrency(),
                movement.getExchangeRateCop(),
                movement.getAmountCop(),
                movement.getPeriodId(),
                movement.getFixedExpenseId());
    }
}
