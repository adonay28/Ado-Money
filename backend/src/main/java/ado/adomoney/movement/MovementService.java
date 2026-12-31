package ado.adomoney.movement;

import ado.adomoney.category.CategoryNotFoundException;
import ado.adomoney.category.CategoryRepository;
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
    private final CategoryRepository categoryRepository;
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;

    public MovementService(
            MovementRepository repository,
            PeriodRepository periodRepository,
            CategoryRepository categoryRepository,
            MovementConversionService conversionService,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.periodRepository = periodRepository;
        this.categoryRepository = categoryRepository;
        this.conversionService = conversionService;
        this.changeLogService = changeLogService;
    }

    @Transactional
    public MovementResponse create(CreateMovementRequest request) {
        validatePeriod(request.periodId());
        validateCategory(request.categoryId());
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
        movement.assignCategory(request.categoryId());

        Movement saved = repository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return MovementResponse.from(saved);
    }

    @Transactional
    public MovementResponse update(String id, CreateMovementRequest request) {
        Movement movement = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new MovementNotFoundException(id));
        validatePeriod(request.periodId());
        validateCategory(request.categoryId());

        movement.update(
                request.type(),
                request.date(),
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                convert(request),
                request.periodId());
        movement.assignCategory(request.categoryId());
        movement.markUpdated();

        Movement saved = repository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return MovementResponse.from(saved);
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
                .map(MovementResponse::from)
                .toList();
    }

    private void validatePeriod(String periodId) {
        if (periodId != null && !periodRepository.existsByIdAndDeletedAtIsNull(periodId)) {
            throw new PeriodNotFoundException(periodId);
        }
    }

    private void validateCategory(String categoryId) {
        if (categoryId != null && !categoryRepository.existsByIdAndDeletedAtIsNull(categoryId)) {
            throw new CategoryNotFoundException(categoryId);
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
}
