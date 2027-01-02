package ado.adomoney.fixedexpense;

import ado.adomoney.sync.ChangeLogRepository;
import ado.adomoney.sync.ChangeLogService;
import ado.adomoney.sync.ChangeOperation;
import ado.adomoney.sync.SyncEntityTypes;
import ado.adomoney.sync.SyncSetting;
import ado.adomoney.sync.SyncSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * En una base que ya sincronizaba, el baseline no vuelve a recorrer las filas.
 * Hay que reemitir los gastos fijos para que el snapshot incluya {@code sortOrder}.
 */
@Component
@Order(2)
public class FixedExpenseSortOrderBackfill implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FixedExpenseSortOrderBackfill.class);

    static final String BACKFILL_KEY = "fixed_expenses.sort_order_changelog_backfill";

    private final FixedExpenseRepository fixedExpenseRepository;
    private final SyncSettingRepository settingRepository;
    private final ChangeLogRepository changeLogRepository;
    private final ChangeLogService changeLogService;

    public FixedExpenseSortOrderBackfill(
            FixedExpenseRepository fixedExpenseRepository,
            SyncSettingRepository settingRepository,
            ChangeLogRepository changeLogRepository,
            ChangeLogService changeLogService) {
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.settingRepository = settingRepository;
        this.changeLogRepository = changeLogRepository;
        this.changeLogService = changeLogService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (changeLogRepository.count() == 0 || settingRepository.existsById(BACKFILL_KEY)) {
            return;
        }
        fixedExpenseRepository.findAll().forEach(fixedExpense -> changeLogService.recordLocal(
                SyncEntityTypes.FIXED_EXPENSE,
                fixedExpense,
                fixedExpense.isDeleted() ? ChangeOperation.DELETE : ChangeOperation.UPSERT));
        settingRepository.saveAndFlush(new SyncSetting(BACKFILL_KEY, Instant.now().toString()));
        log.info("Changelog actualizado con el orden de los gastos fijos");
    }
}
