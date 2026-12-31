package ado.adomoney.fixedexpense;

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
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;

    public FixedExpenseService(
            FixedExpenseRepository repository,
            MovementRepository movementRepository,
            PeriodRepository periodRepository,
            MovementConversionService conversionService,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.periodRepository = periodRepository;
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
        FixedExpense fixedExpense = new FixedExpense(
                request.description().trim(),
                request.originalAmount(),
                request.currency());

        FixedExpense saved = repository.saveAndFlush(fixedExpense);
        changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public FixedExpenseResponse update(String id, CreateFixedExpenseRequest request) {
        FixedExpense fixedExpense = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));

        fixedExpense.update(
                request.description().trim(),
                request.originalAmount(),
                request.currency());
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

        Movement saved = movementRepository.saveAndFlush(movement);
        changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
        return toMovementResponse(saved);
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
                fixedExpense.getCurrency());
    }

    private MovementResponse toMovementResponse(Movement movement) {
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
