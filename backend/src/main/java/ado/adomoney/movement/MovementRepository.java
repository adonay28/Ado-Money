package ado.adomoney.movement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MovementRepository extends JpaRepository<Movement, String> {

    Optional<Movement> findByIdAndDeletedAtIsNull(String id);

    List<Movement> findByDeletedAtIsNullOrderByCreatedAtAsc();

    List<Movement> findByPeriodIdAndDeletedAtIsNullOrderByCreatedAtAsc(String periodId);

    boolean existsByFixedExpenseIdAndPeriodIdAndDeletedAtIsNull(String fixedExpenseId, String periodId);
}
