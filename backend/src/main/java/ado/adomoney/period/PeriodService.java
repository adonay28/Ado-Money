package ado.adomoney.period;

import ado.adomoney.sync.ChangeLogService;
import ado.adomoney.sync.ChangeOperation;
import ado.adomoney.sync.SyncEntityTypes;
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

    public static final int PERIOD_DAYS = 14;

    private final PeriodRepository repository;
    private final ChangeLogService changeLogService;

    public PeriodService(PeriodRepository repository, ChangeLogService changeLogService) {
        this.repository = repository;
        this.changeLogService = changeLogService;
    }

    @Transactional
    public PeriodResponse create(CreatePeriodRequest request) {
        if (repository.existsByStartDateAndDeletedAtIsNull(request.startDate())) {
            throw new IllegalArgumentException("Ya existe una quincena que empieza el " + request.startDate());
        }

        LocalDate endDate = request.startDate().plusDays(PERIOD_DAYS - 1L);
        Period saved = repository.saveAndFlush(new Period(request.startDate(), endDate));
        changeLogService.recordLocal(SyncEntityTypes.PERIOD, saved, ChangeOperation.UPSERT);
        return toResponse(saved);
    }

    public List<PeriodResponse> list() {
        return repository.findAllByDeletedAtIsNullOrderByStartDateAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    public PeriodResponse initial(LocalDate today) {
        List<Period> periods = repository.findAllByDeletedAtIsNullOrderByStartDateAsc();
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
