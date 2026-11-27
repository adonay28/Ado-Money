package ado.adomoney.debt;

import ado.adomoney.movement.MovementConversionService;
import ado.adomoney.movement.MovementCurrency;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class DebtService {

    private final DebtRepository repository;
    private final MovementConversionService conversionService;

    public DebtService(DebtRepository repository, MovementConversionService conversionService) {
        this.repository = repository;
        this.conversionService = conversionService;
    }

    @Transactional(readOnly = true)
    public List<DebtResponse> list() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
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

        return toResponse(repository.saveAndFlush(debt));
    }

    @Transactional
    public DebtResponse update(Long id, CreateDebtRequest request) {
        Debt debt = repository.findById(id)
                .orElseThrow(() -> new DebtNotFoundException(id));

        debt.update(
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate(request),
                toCop(request));

        return toResponse(repository.saveAndFlush(debt));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new DebtNotFoundException(id);
        }
        repository.deleteById(id);
    }

    private BigDecimal toCop(CreateDebtRequest request) {
        return conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCopPerUsd());
    }

    private BigDecimal storedRate(CreateDebtRequest request) {
        return request.currency() == MovementCurrency.USD
                ? request.exchangeRateCopPerUsd()
                : null;
    }

    private DebtResponse toResponse(Debt debt) {
        return new DebtResponse(
                debt.getId(),
                debt.getDescription(),
                debt.getOriginalAmount(),
                debt.getCurrency(),
                debt.getExchangeRateCopPerUsd(),
                debt.getAmountCop());
    }
}
