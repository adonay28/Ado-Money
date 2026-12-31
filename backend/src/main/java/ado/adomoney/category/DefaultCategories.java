package ado.adomoney.category;

import ado.adomoney.fixedexpense.FixedExpenseRepository;
import ado.adomoney.movement.MovementRepository;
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

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Crea la lista inicial una sola vez. La marca vive en {@code sync_settings}, que viaja
 * con la base y sus respaldos. Los identificadores son deterministas para que dos equipos
 * que aún no se han sincronizado no dupliquen las mismas categorías.
 */
@Component
@Order(0)
public class DefaultCategories implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DefaultCategories.class);

    static final String SEEDED_KEY = "categories.seeded";
    static final String BACKFILL_KEY = "categories.changelog_backfill";

    private static final List<Seed> DEFAULTS = List.of(
            new Seed("Trabajo", CategoryIcon.WORK),
            new Seed("Vivienda", CategoryIcon.HOME),
            new Seed("Alimentación", CategoryIcon.FOOD),
            new Seed("Transporte", CategoryIcon.TRANSPORT),
            new Seed("Entretenimiento", CategoryIcon.ENTERTAINMENT),
            new Seed("Otros", CategoryIcon.OTHER));

    private final CategoryRepository categoryRepository;
    private final MovementRepository movementRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final SyncSettingRepository settingRepository;
    private final ChangeLogRepository changeLogRepository;
    private final ChangeLogService changeLogService;

    public DefaultCategories(
            CategoryRepository categoryRepository,
            MovementRepository movementRepository,
            FixedExpenseRepository fixedExpenseRepository,
            SyncSettingRepository settingRepository,
            ChangeLogRepository changeLogRepository,
            ChangeLogService changeLogService) {
        this.categoryRepository = categoryRepository;
        this.movementRepository = movementRepository;
        this.fixedExpenseRepository = fixedExpenseRepository;
        this.settingRepository = settingRepository;
        this.changeLogRepository = changeLogRepository;
        this.changeLogService = changeLogService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean changelogAlreadyUsed = changeLogRepository.count() > 0;
        seedIfNeeded(changelogAlreadyUsed);
        backfillSnapshotsIfNeeded(changelogAlreadyUsed);
    }

    private void seedIfNeeded(boolean changelogAlreadyUsed) {
        if (settingRepository.existsById(SEEDED_KEY)) {
            return;
        }

        Instant seedTime = Instant.parse("2026-11-27T00:00:00Z");
        int index = 0;
        for (Seed seed : DEFAULTS) {
            String id = deterministicId(seed.name());
            if (!categoryRepository.existsById(id)) {
                Category category = new Category(id, seed.name(), seed.icon());
                // El constructor marca la hora actual; el orden de la lista sigue el de alta.
                categoryRepository.saveAndFlush(category);
                if (changelogAlreadyUsed) {
                    changeLogService.recordLocal(SyncEntityTypes.CATEGORY, category, ChangeOperation.UPSERT);
                }
            }
            index++;
        }
        settingRepository.saveAndFlush(new SyncSetting(SEEDED_KEY, seedTime.plusSeconds(index).toString()));
        log.info("Lista inicial de categorías creada");
    }

    /**
     * En una base que ya sincronizaba, el baseline no vuelve a recorrer las filas.
     * Hay que anotar categorías nuevas y los snapshots que ahora incluyen {@code categoryId}.
     */
    private void backfillSnapshotsIfNeeded(boolean changelogAlreadyUsed) {
        if (!changelogAlreadyUsed || settingRepository.existsById(BACKFILL_KEY)) {
            return;
        }
        movementRepository.findAll().forEach(movement -> changeLogService.recordLocal(
                SyncEntityTypes.MOVEMENT,
                movement,
                movement.isDeleted() ? ChangeOperation.DELETE : ChangeOperation.UPSERT));
        fixedExpenseRepository.findAll().forEach(fixedExpense -> changeLogService.recordLocal(
                SyncEntityTypes.FIXED_EXPENSE,
                fixedExpense,
                fixedExpense.isDeleted() ? ChangeOperation.DELETE : ChangeOperation.UPSERT));
        settingRepository.saveAndFlush(new SyncSetting(BACKFILL_KEY, Instant.now().toString()));
        log.info("Changelog actualizado con categorías y categoryId");
    }

    static String deterministicId(String name) {
        return UUID.nameUUIDFromBytes(("ado-money.category:" + name).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private record Seed(String name, CategoryIcon icon) {
    }
}
