package ado.adomoney.sync;

import ado.adomoney.category.CategoryRepository;
import ado.adomoney.debt.DebtRepository;
import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.period.PeriodRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Order(1)
public class SyncBaselineService implements ApplicationRunner {

    private final ChangeLogRepository changeLogRepository;
    private final PeriodRepository periodRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final DebtRepository debtRepository;
    private final MovementRepository movementRepository;
    private final CategoryRepository categoryRepository;
    private final ChangeLogService changeLogService;

    public SyncBaselineService(
            ChangeLogRepository changeLogRepository,
            PeriodRepository periodRepository,
            FixedExpenseRepository fixedExpenseRepository,
            DebtRepository debtRepository,
            MovementRepository movementRepository,
            CategoryRepository categoryRepository,
            ChangeLogService changeLogService) {
        this.changeLogRepository = changeLogRepository;
        this.periodRepository = periodRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.debtRepository = debtRepository;
        this.movementRepository = movementRepository;
        this.categoryRepository = categoryRepository;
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
        categoryRepository.findAll().forEach(category ->
                changeLogService.recordLocal(SyncEntityTypes.CATEGORY, category, ChangeOperation.UPSERT));
    }
}
