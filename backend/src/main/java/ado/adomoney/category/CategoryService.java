package ado.adomoney.category;

import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.MovementRepository;
import org.springframework.data.domain.Sort;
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

    public CategoryService(
            CategoryRepository repository,
            MovementRepository movementRepository,
            FixedExpenseRepository fixedExpenseRepository) {
        this.repository = repository;
        this.movementRepository = movementRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return toResponses(repository.findAll(Sort.by(Sort.Direction.ASC, "id")));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        validateUniqueName(name, null);

        return toResponse(repository.saveAndFlush(new Category(name, request.icon())));
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = repository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
        String name = request.name().trim();
        validateUniqueName(name, id);

        category.update(name, request.icon());

        return toResponse(repository.saveAndFlush(category));
    }

    /** Los registros que la usan se conservan intactos y quedan sin categoría. */
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new CategoryNotFoundException(id);
        }
        movementRepository.clearCategory(id);
        fixedExpenseRepository.clearCategory(id);
        repository.deleteById(id);
    }

    // Se compara en Java porque lower() de SQLite no trata las letras con tilde.
    private void validateUniqueName(String name, Long ownId) {
        boolean taken = repository.findAll().stream()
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
        Map<Long, Long> movements = countById(movementRepository.countByCategory());
        Map<Long, Long> fixedExpenses = countById(fixedExpenseRepository.countByCategory());

        return categories.stream()
                .map(category -> new CategoryResponse(
                        category.getId(),
                        category.getName(),
                        category.getIcon(),
                        movements.getOrDefault(category.getId(), 0L),
                        fixedExpenses.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    private Map<Long, Long> countById(List<CategoryUsage> usages) {
        return usages.stream()
                .collect(Collectors.toMap(CategoryUsage::getCategoryId, CategoryUsage::getUsages));
    }
}
