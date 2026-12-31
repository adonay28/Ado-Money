package ado.adomoney.movement;

import ado.adomoney.category.CategoryUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MovementRepository extends JpaRepository<Movement, String> {

    Optional<Movement> findByIdAndDeletedAtIsNull(String id);

    List<Movement> findByDeletedAtIsNullOrderByCreatedAtAsc();

    List<Movement> findByPeriodIdAndDeletedAtIsNullOrderByCreatedAtAsc(String periodId);

    boolean existsByFixedExpenseIdAndPeriodIdAndDeletedAtIsNull(String fixedExpenseId, String periodId);

    List<Movement> findByCategoryId(String categoryId);

    @Query("""
            select record.categoryId as categoryId, count(record) as usages
            from Movement record
            where record.categoryId is not null and record.deletedAt is null
            group by record.categoryId""")
    List<CategoryUsage> countByCategory();
}
