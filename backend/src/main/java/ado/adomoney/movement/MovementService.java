package ado.adomoney.movement;

import ado.adomoney.period.PeriodRepository;
import ado.adomoney.plan.PeriodNotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class MovementService {

    private final MovementRepository repository;
    private final PeriodRepository periodRepository;
    private final MovementConversionService conversionService;

    public MovementService(
            MovementRepository repository,
            PeriodRepository periodRepository,
            MovementConversionService conversionService) {
        this.repository = repository;
        this.periodRepository = periodRepository;
        this.conversionService = conversionService;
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

        return toResponse(repository.saveAndFlush(movement));
    }

    @Transactional
    public MovementResponse update(Long id, CreateMovementRequest request) {
        Movement movement = repository.findById(id)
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

        return toResponse(repository.saveAndFlush(movement));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new MovementNotFoundException(id);
        }
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<MovementResponse> list() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::toResponse)
                .toList();
    }

    private void validatePeriod(Long periodId) {
        if (periodId != null && !periodRepository.existsById(periodId)) {
            throw new PeriodNotFoundException(periodId);
        }
    }

    private BigDecimal convert(CreateMovementRequest request) {
        return conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCopPerUsd());
    }

    private BigDecimal storedRate(CreateMovementRequest request) {
        return request.currency() == MovementCurrency.USD
                ? request.exchangeRateCopPerUsd()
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
                movement.getExchangeRateCopPerUsd(),
                movement.getAmountCop(),
                movement.getPeriodId(),
                movement.getFixedExpenseId());
    }
}
