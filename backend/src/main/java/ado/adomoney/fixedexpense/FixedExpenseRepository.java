package ado.adomoney.fixedexpense;

import ado.adomoney.category.CategoryUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, String> {

    Optional<FixedExpense> findByIdAndDeletedAtIsNull(String id);

    List<FixedExpense> findByDeletedAtIsNullOrderBySortOrderAscCreatedAtAsc();

    @Query("select coalesce(max(record.sortOrder), -1) from FixedExpense record")
    int findMaxSortOrder();

    boolean existsByIdAndDeletedAtIsNull(String id);

    List<FixedExpense> findByCategoryId(String categoryId);

    @Query("""
            select record.categoryId as categoryId, count(record) as usages
            from FixedExpense record
            where record.categoryId is not null and record.deletedAt is null
            group by record.categoryId""")
    List<CategoryUsage> countByCategory();
}
