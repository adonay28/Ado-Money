package ado.adomoney.debt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DebtRepository extends JpaRepository<Debt, String> {

    Optional<Debt> findByIdAndDeletedAtIsNull(String id);

    List<Debt> findByDeletedAtIsNullOrderByCreatedAtAsc();
}
