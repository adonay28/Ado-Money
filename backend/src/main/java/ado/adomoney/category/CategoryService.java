package ado.adomoney.category;

import ado.adomoney.fixedexpense.FixedExpense;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.Movement;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.sync.ChangeLogService;
import ado.adomoney.sync.ChangeOperation;
import ado.adomoney.sync.SyncEntityTypes;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CategoryService {

    private final CategoryRepository repository;
    private final MovementRepository movementRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final ChangeLogService changeLogService;

    public CategoryService(
            CategoryRepository repository,
            MovementRepository movementRepository,
            FixedExpenseRepository fixedExpenseRepository,
            ChangeLogService changeLogService) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.changeLogService = changeLogService;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return toResponses(repository.findByDeletedAtIsNullOrderByCreatedAtAsc());
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        validateUniqueName(name, null);

        Category saved = repository.saveAndFlush(new Category(name, request.icon()));
        changeLogService.recordLocal(SyncEntityTypes.CATEGORY, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    @Transactional
    public CategoryResponse update(String id, CategoryRequest request) {
        Category category = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
        String name = request.name().trim();
        validateUniqueName(name, id);

        category.update(name, request.icon());
        category.markUpdated();

        Category saved = repository.saveAndFlush(category);
        changeLogService.recordLocal(SyncEntityTypes.CATEGORY, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    /** Los registros que la usan se conservan intactos y quedan sin categoría. */
    @Transactional
    public void delete(String id) {
        Category category = repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
        clearAssignments(id);
        category.markDeleted();
        Category saved = repository.saveAndFlush(category);
        changeLogService.recordLocal(SyncEntityTypes.CATEGORY, saved, ChangeOperation.DELETE);
    }

    /**
     * Quita la categoría de movimientos y gastos fijos sin tocar importes.
     * Los registros vivos se anotan en el changelog para que los teléfonos lo vean.
     */
    @Transactional
    public void clearAssignments(String categoryId) {
        for (Movement movement : movementRepository.findByCategoryId(categoryId)) {
            movement.assignCategory(null);
            if (!movement.isDeleted()) {
                movement.markUpdated();
            }
            Movement saved = movementRepository.saveAndFlush(movement);
            if (!saved.isDeleted()) {
                changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, saved, ChangeOperation.UPSERT);
            }
        }
        for (FixedExpense fixedExpense : fixedExpenseRepository.findByCategoryId(categoryId)) {
            fixedExpense.assignCategory(null);
            if (!fixedExpense.isDeleted()) {
                fixedExpense.markUpdated();
            }
            FixedExpense saved = fixedExpenseRepository.saveAndFlush(fixedExpense);
            if (!saved.isDeleted()) {
                changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, saved, ChangeOperation.UPSERT);
            }
        }
    }

    public void validateAssignable(String categoryId) {
        if (categoryId != null && !repository.existsByIdAndDeletedAtIsNull(categoryId)) {
            throw new CategoryNotFoundException(categoryId);
        }
    }

    public void validateUniqueName(String name, String ownId) {
        boolean taken = repository.findByDeletedAtIsNullOrderByCreatedAtAsc().stream()
                .anyMatch(category -> !category.getId().equals(ownId)
                        && category.getName().equalsIgnoreCase(name));
        if (taken) {
            throw new CategoryAlreadyExistsException(name);
        }
    }

    private CategoryResponse toResponse(Category category) {
        return toResponses(List.of(category)).getFirst();
    }

    private List<CategoryResponse> toResponses(List<Category> categories) {
        Map<String, Long> movements = countById(movementRepository.countByCategory());
        Map<String, Long> fixedExpenses = countById(fixedExpenseRepository.countByCategory());

        return categories.stream()
                .map(category -> new CategoryResponse(
                        category.getId(),
                        category.getName(),
                        category.getIcon(),
                        movements.getOrDefault(category.getId(), 0L),
                        fixedExpenses.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    private Map<String, Long> countById(List<CategoryUsage> usages) {
        return usages.stream()
                .collect(Collectors.toMap(CategoryUsage::getCategoryId, CategoryUsage::getUsages));
    }
}
