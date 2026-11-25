package ado.adomoney.movement;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class MovementService {

    private final MovementRepository repository;
    private final MovementConversionService conversionService;

    public MovementService(MovementRepository repository, MovementConversionService conversionService) {
        this.repository = repository;
        this.conversionService = conversionService;
    }

    @Transactional
    public MovementResponse create(CreateMovementRequest request) {
        BigDecimal amountCop = conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCopPerUsd());

        BigDecimal storedRate = request.currency() == MovementCurrency.USD
                ? request.exchangeRateCopPerUsd()
                : null;

        Movement movement = new Movement(
                request.type(),
                request.date(),
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate,
                amountCop);

        return toResponse(repository.saveAndFlush(movement));
    }

    @Transactional
    public MovementResponse update(Long id, CreateMovementRequest request) {
        Movement movement = repository.findById(id)
                .orElseThrow(() -> new MovementNotFoundException(id));

        BigDecimal amountCop = conversionService.toCop(
                request.originalAmount(),
                request.currency(),
                request.exchangeRateCopPerUsd());

        BigDecimal storedRate = request.currency() == MovementCurrency.USD
                ? request.exchangeRateCopPerUsd()
                : null;

        movement.update(
                request.type(),
                request.date(),
                request.description().trim(),
                request.originalAmount(),
                request.currency(),
                storedRate,
                amountCop);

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
        Sort sort = Sort.by(Sort.Direction.ASC, "date").and(Sort.by(Sort.Direction.ASC, "id"));
        return repository.findAll(sort).stream()
                .map(this::toResponse)
                .toList();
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
                movement.getAmountCop());
    }
}
