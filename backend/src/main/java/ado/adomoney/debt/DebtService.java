package ado.adomoney.debt;

import ado.adomoney.movement.MovementConversionService;
import ado.adomoney.sync.ChangeLogService;
import ado.adomoney.sync.ChangeOperation;
import ado.adomoney.sync.SyncEntityTypes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class DebtService {

    private final DebtRepository repository;
    private final MovementConversionService conversionService;
    private final ChangeLogService changeLogService;

    public DebtService(
            DebtRepository repository,
            MovementConversionService conversionService,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.conversionService = conversionService;
        this.changeLogService = changeLogService;
    }

    @Transactional(readOnly = true)
    public List<DebtResponse> list() {
        return repository.findByDeletedAtIsNullOrderByCreatedAtAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public DebtResponse create(CreateDebtRequest request) {
        Debt debt = new Debt(
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                toCop(request));

        Debt saved = repository.saveAndFlush(debt);
        changeLogService.recordLocal(SyncEntityTypes.DEBT, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public DebtResponse update(String id, CreateDebtRequest request) {
        Debt debt = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new DebtNotFoundException(id));

        debt.update(
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                toCop(request));
        debt.markUpdated();

        Debt saved = repository.saveAndFlush(debt);
        changeLogService.recordLocal(SyncEntityTypes.DEBT, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public void delete(String id) {
        Debt debt = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new DebtNotFoundException(id));
        debt.markDeleted();
        Debt saved = repository.saveAndFlush(debt);
        changeLogService.recordLocal(SyncEntityTypes.DEBT, saved, ChangeOperation.DELETE);
    }

    private BigDecimal toCop(CreateDebtRequest request) {
        return conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCop());
    }

    private BigDecimal storedRate(CreateDebtRequest request) {
        return request.currency().requiresCopRate()
                ? request.exchangeRateCop()
                : null;
    }

    private DebtResponse toResponse(Debt debt) {
        return new DebtResponse(
                debt.getId(),
                debt.getDescription(),
                debt.getOriginalAmount(),
                debt.getCurrency(),
                debt.getExchangeRateCop(),
                debt.getAmountCop());
    }
}
