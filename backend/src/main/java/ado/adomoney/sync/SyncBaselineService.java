package ado.adomoney.sync;

import ado.adomoney.debt.DebtRepository;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.period.PeriodRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SyncBaselineService implements ApplicationRunner {

    private final ChangeLogRepository changeLogRepository;
    private final PeriodRepository periodRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final DebtRepository debtRepository;
    private final MovementRepository movementRepository;
    private final ChangeLogService changeLogService;

    public SyncBaselineService(
            ChangeLogRepository changeLogRepository,
            PeriodRepository periodRepository,
            FixedExpenseRepository fixedExpenseRepository,
            DebtRepository debtRepository,
            MovementRepository movementRepository,
            ChangeLogService changeLogService) {
        this.changeLogRepository = changeLogRepository;
        this.periodRepository = periodRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.debtRepository = debtRepository;
        this.movementRepository = movementRepository;
        this.changeLogService = changeLogService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (changeLogRepository.count() > 0) {
            return;
        }
        periodRepository.findAll().forEach(period ->
                changeLogService.recordLocal(SyncEntityTypes.PERIOD, period, ChangeOperation.UPSERT));
        fixedExpenseRepository.findAll().forEach(fixedExpense ->
                changeLogService.recordLocal(SyncEntityTypes.FIXED_EXPENSE, fixedExpense, ChangeOperation.UPSERT));
        debtRepository.findAll().forEach(debt ->
                changeLogService.recordLocal(SyncEntityTypes.DEBT, debt, ChangeOperation.UPSERT));
        movementRepository.findAll().forEach(movement ->
                changeLogService.recordLocal(SyncEntityTypes.MOVEMENT, movement, ChangeOperation.UPSERT));
    }
}
