package ado.adomoney.sync;

import ado.adomoney.category.Category;
import ado.adomoney.debt.Debt;
import ado.adomoney.fixedexpense.FixedExpense;
import ado.adomoney.movement.Movement;
import ado.adomoney.period.Period;
import ado.adomoney.persistence.SyncEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class SyncSnapshotMapper {

    public Map<String, Object> toSnapshot(String entityType, SyncEntity entity) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", entity.getId());
        snapshot.put("createdAt", entity.getCreatedAt());
        snapshot.put("updatedAt", entity.getUpdatedAt());
        snapshot.put("version", entity.getVersion());
        snapshot.put("deletedAt", entity.getDeletedAt());
        snapshot.put("lastOpId", entity.getLastOpId());

        switch (entityType) {
            case SyncEntityTypes.MOVEMENT -> {
                Movement movement = (Movement) entity;
                snapshot.put("type", movement.getType().name());
                snapshot.put("date", movement.getDate() == null ? null : movement.getDate().toString());
                snapshot.put("description", movement.getDescription());
                snapshot.put("originalAmount", decimal(movement.getOriginalAmount()));
                snapshot.put("currency", movement.getCurrency().name());
                snapshot.put("exchangeRateCop", decimal(movement.getExchangeRateCop()));
                snapshot.put("amountCop", decimal(movement.getAmountCop()));
                snapshot.put("periodId", movement.getPeriodId());
                snapshot.put("fixedExpenseId", movement.getFixedExpenseId());
                snapshot.put("categoryId", movement.getCategoryId());
            }
            case SyncEntityTypes.PERIOD -> {
                Period period = (Period) entity;
                snapshot.put("startDate", period.getStartDate().toString());
                snapshot.put("endDate", period.getEndDate().toString());
            }
            case SyncEntityTypes.FIXED_EXPENSE -> {
                FixedExpense fixedExpense = (FixedExpense) entity;
                snapshot.put("description", fixedExpense.getDescription());
                snapshot.put("originalAmount", decimal(fixedExpense.getOriginalAmount()));
                snapshot.put("currency", fixedExpense.getCurrency().name());
                snapshot.put("categoryId", fixedExpense.getCategoryId());
                snapshot.put("dueDay", fixedExpense.getDueDay());
                snapshot.put("icon", fixedExpense.getIcon().name());
                snapshot.put("sortOrder", fixedExpense.getSortOrder());
            }
            case SyncEntityTypes.DEBT -> {
                Debt debt = (Debt) entity;
                snapshot.put("description", debt.getDescription());
                snapshot.put("originalAmount", decimal(debt.getOriginalAmount()));
                snapshot.put("currency", debt.getCurrency().name());
                snapshot.put("exchangeRateCop", decimal(debt.getExchangeRateCop()));
                snapshot.put("amountCop", decimal(debt.getAmountCop()));
            }
            case SyncEntityTypes.CATEGORY -> {
                Category category = (Category) entity;
                snapshot.put("name", category.getName());
                snapshot.put("icon", category.getIcon().name());
            }
            default -> throw new IllegalArgumentException("Entidad de sincronización desconocida: " + entityType);
        }
        return snapshot;
    }

    private String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
