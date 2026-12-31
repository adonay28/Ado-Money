package ado.adomoney.movement;

import ado.adomoney.category.CategoryUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MovementRepository extends JpaRepository<Movement, Long> {

    List<Movement> findByPeriodIdOrderByIdAsc(Long periodId);

    boolean existsByFixedExpenseIdAndPeriodId(Long fixedExpenseId, Long periodId);

    @Query("""
            select record.categoryId as categoryId, count(record) as usages
            from Movement record
            where record.categoryId is not null
            group by record.categoryId""")
    List<CategoryUsage> countByCategory();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Movement record set record.categoryId = null where record.categoryId = :categoryId")
    void clearCategory(Long categoryId);
}
