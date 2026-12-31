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
import org.springframework.data.domain.Sort;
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

    public FixedExpenseService(
            FixedExpenseRepository repository,
            MovementRepository movementRepository,
            PeriodRepository periodRepository,
            CategoryRepository categoryRepository,
            MovementConversionService conversionService) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.periodRepository = periodRepository;
        this.categoryRepository = categoryRepository;
        this.conversionService = conversionService;
    }

    @Transactional(readOnly = true)
    public List<FixedExpenseResponse> list() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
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

        return toResponse(repository.saveAndFlush(fixedExpense));
    }

    @Transactional
    public FixedExpenseResponse update(Long id, CreateFixedExpenseRequest request) {
        FixedExpense fixedExpense = repository.findById(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));
        validateCategory(request.categoryId());

        fixedExpense.update(
                request.description().trim(),
                request.originalAmount(),
                request.currency());
        fixedExpense.assignCategory(request.categoryId());

        return toResponse(repository.saveAndFlush(fixedExpense));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new FixedExpenseNotFoundException(id);
        }
        repository.deleteById(id);
    }

    @Transactional
    public MovementResponse apply(Long id, ApplyFixedExpenseRequest request) {
        FixedExpense fixedExpense = repository.findById(id)
                .orElseThrow(() -> new FixedExpenseNotFoundException(id));

        if (!periodRepository.existsById(request.periodId())) {
            throw new PeriodNotFoundException(request.periodId());
        }

        if (movementRepository.existsByFixedExpenseIdAndPeriodId(id, request.periodId())) {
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

        return MovementResponse.from(movementRepository.saveAndFlush(movement));
    }

    private void validateCategory(Long categoryId) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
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
                fixedExpense.getCategoryId());
    }
}
