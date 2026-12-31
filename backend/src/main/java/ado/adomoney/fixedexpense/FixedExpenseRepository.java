package ado.adomoney.fixedexpense;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, String> {

    Optional<FixedExpense> findByIdAndDeletedAtIsNull(String id);

    List<FixedExpense> findByDeletedAtIsNullOrderByCreatedAtAsc();

    boolean existsByIdAndDeletedAtIsNull(String id);
}
