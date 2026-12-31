package ado.adomoney.fixedexpense;

import ado.adomoney.category.CategoryUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, Long> {

    @Query("""
            select record.categoryId as categoryId, count(record) as usages
            from FixedExpense record
            where record.categoryId is not null
            group by record.categoryId""")
    List<CategoryUsage> countByCategory();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update FixedExpense record set record.categoryId = null where record.categoryId = :categoryId")
    void clearCategory(Long categoryId);
}
