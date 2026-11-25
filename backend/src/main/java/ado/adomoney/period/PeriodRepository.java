package ado.adomoney.period;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PeriodRepository extends JpaRepository<Period, Long> {

    boolean existsByStartDate(LocalDate startDate);

    List<Period> findAllByOrderByStartDateAsc();
}
