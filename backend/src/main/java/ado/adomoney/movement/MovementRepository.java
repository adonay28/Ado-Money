package ado.adomoney.movement;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface MovementRepository extends JpaRepository<Movement, Long> {

    List<Movement> findByDateBetweenOrderByDateAscIdAsc(LocalDate startDate, LocalDate endDate);
}
