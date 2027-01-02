package ado.adomoney.fixedexpense;

import ado.adomoney.category.CategoryNotFoundException;
import ado.adomoney.category.CategoryRepository;
import ado.adomoney.movement.Movement;
import ado.adomoney.movement.MovementConversionService;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.movement.MovementResponse;
import ado.adomoney.movement.MovementType;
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
public class FixedExpenseService {

    private final FixedExpenseRepository repository;
    private final MovementRepository movementRepository;
    private final PeriodRepository periodRepository;
    private final CategoryRepository categoryRepository;
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;

    public FixedExpenseService(
            FixedExpenseRepository repository,
            MovementRepository movementRepository,
            PeriodRepository periodRepository,
            CategoryRepository categoryRepository,
            MovementConversionService conversionService,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.periodRepository = periodRepository;
        this.categoryRepository = categoryRepository;
        this.conversionService = conversionService;
        this.changeLogService = changeLogService;
    }

    @Transactional(readOnly = true)
    public List<FixedExpenseResponse> list() {
        return repository.findByDeletedAtIsNullOrderByCreatedAtAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public FixedExpenseResponse create(CreateFixedExpenseRequest request) {
        validateCategory(request.categoryId());

        FixedExpense fixedExpense = new FixedExpense(
                request.description().trim(),
                request.originalAmount(),
                request.currency());
        fixedExpense.assignCategory(request.categoryId());
        fixedExpense.assignDueDay(request.dueDay());
        fixedExpense.assignIcon(request.icon());

        FixedExpense saved = repository.saveAndFlush(fixedExpense);
        changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public FixedExpenseResponse update(String id, CreateFixedExpenseRequest request) {
        FixedExpense fixedExpense = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));
        validateCategory(request.categoryId());

        fixedExpense.update(
                request.description().trim(),
                request.originalAmount(),
                request.currency());
        fixedExpense.assignCategory(request.categoryId());
        fixedExpense.assignDueDay(request.dueDay());
        if (request.icon() != null) {
            fixedExpense.assignIcon(request.icon());
        }
        fixedExpense.markUpdated();

        FixedExpense saved = repository.saveAndFlush(fixedExpense);
        changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public void delete(String id) {
        FixedExpense fixedExpense = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));
        fixedExpense.markDeleted();
        FixedExpense saved = repository.saveAndFlush(fixedExpense);
        changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, saved, ChangeOperation.DELETE);
    }

    @Transactional
    public MovementResponse apply(String id, ApplyFixedExpenseRequest request) {
        FixedExpense fixedExpense = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));

        if (!periodRepository.existsByIdAndDeletedAtIsNull(request.periodId())) {
            throw new PeriodNotFoundException(request.periodId());
        }

        if (movementRepository.existsByFixedExpenseIdAndPeriodIdAndDeletedAtIsNull(id, request.periodId())) {
            throw new FixedExpenseAlreadyAppliedException(fixedExpense.getDescription());
        }

        BigDecimal rate = storedRate(fixedExpense, request);
        BigDecimal amountCop = conversionService.toCop(
                fixedExpense.getOriginalAmount(),
                fixedExpense.getCurrency(),
                rate);

        Movement movement = new Movement(
                MovementType.EXPENSE,
                null,
                fixedExpense.getDescription(),
                fixedExpense.getOriginalAmount(),
                fixedExpense.getCurrency(),
                rate,
                amountCop,
                request.periodId());
        movement.linkFixedExpense(id);
        movement.assignCategory(fixedExpense.getCategoryId());

        Movement saved = movementRepository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return MovementResponse.from(saved);
    }

    private void validateCategory(String categoryId) {
        if (categoryId != null && !categoryRepository.existsByIdAndDeletedAtIsNull(categoryId)) {
            throw new CategoryNotFoundException(categoryId);
        }
    }

    private BigDecimal storedRate(FixedExpense fixedExpense, ApplyFixedExpenseRequest request) {
        if (!fixedExpense.getCurrency().requiresCopRate()) {
            return null;
        }

        if (request.exchangeRateCop() == null) {
            throw new IllegalArgumentException(
                    "La tasa COP es obligatoria para gastos fijos en moneda extranjera");
        }

        return request.exchangeRateCop();
    }

    private FixedExpenseResponse toResponse(FixedExpense fixedExpense) {
        return new FixedExpenseResponse(
                fixedExpense.getId(),
                fixedExpense.getDescription(),
                fixedExpense.getOriginalAmount(),
                fixedExpense.getCurrency(),
                fixedExpense.getCategoryId(),
                fixedExpense.getDueDay(),
                fixedExpense.getIcon());
    }
}
