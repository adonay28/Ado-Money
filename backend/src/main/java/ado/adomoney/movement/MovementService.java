package ado.adomoney.movement;

import ado.adomoney.category.CategoryNotFoundException;
import ado.adomoney.category.CategoryRepository;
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
    private final CategoryRepository categoryRepository;
    private final MovementConversionService conversionService;

    public MovementService(
            MovementRepository repository,
            PeriodRepository periodRepository,
            CategoryRepository categoryRepository,
            MovementConversionService conversionService) {
        this.repository = repository;
        this.periodRepository = periodRepository;
        this.categoryRepository = categoryRepository;
        this.conversionService = conversionService;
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

        return MovementResponse.from(repository.saveAndFlush(movement));
    }

    @Transactional
    public MovementResponse update(Long id, CreateMovementRequest request) {
        Movement movement = repository.findById(id)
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

        return MovementResponse.from(repository.saveAndFlush(movement));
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
                .map(MovementResponse::from)
                .toList();
    }

    private void validatePeriod(Long periodId) {
        if (periodId != null && !periodRepository.existsById(periodId)) {
            throw new PeriodNotFoundException(periodId);
        }
    }

    private void validateCategory(Long categoryId) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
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
