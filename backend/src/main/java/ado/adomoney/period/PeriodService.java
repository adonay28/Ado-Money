package ado.adomoney.period;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class PeriodService {

    static final int PERIOD_DAYS = 14;

    private final PeriodRepository repository;

    public PeriodService(PeriodRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public PeriodResponse create(CreatePeriodRequest request) {
        if (repository.existsByStartDate(request.startDate())) {
            throw new IllegalArgumentException("Ya existe una quincena que empieza el " + request.startDate());
        }

        LocalDate endDate = request.startDate().plusDays(PERIOD_DAYS - 1L);
        return toResponse(repository.saveAndFlush(new Period(request.startDate(), endDate)));
    }

    public List<PeriodResponse> list() {
        return repository.findAllByOrderByStartDateAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public PeriodResponse initial(LocalDate today) {
        List<Period> periods = repository.findAllByOrderByStartDateAsc();
        if (periods.isEmpty()) {
            return null;
        }

        Optional<Period> current = periods.stream()
                .filter(period -> !today.isBefore(period.getStartDate()) && !today.isAfter(period.getEndDate()))
                .findFirst();
        if (current.isPresent()) {
            return toResponse(current.get());
        }

        return periods.stream()
                .min(Comparator
                        .comparingLong((Period period) -> Math.abs(ChronoUnit.DAYS.between(today, period.getStartDate())))
                        .thenComparing(period -> period.getStartDate().isBefore(today) ? 1 : 0)
                        .thenComparing(Period::getStartDate))
                .map(this::toResponse)
                .orElse(null);
    }

    private PeriodResponse toResponse(Period period) {
        return new PeriodResponse(period.getId(), period.getStartDate(), period.getEndDate());
    }
}
