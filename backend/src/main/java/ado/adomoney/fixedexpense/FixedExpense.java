package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;
import ado.adomoney.persistence.SyncEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "fixed_expenses")
public class FixedExpense extends SyncEntity {

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "original_amount", nullable = false, precision = 38, scale = 18)
    private BigDecimal originalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency", nullable = false, length = 10)
    private MovementCurrency currency;

    @Column(name = "category_id", length = 36, columnDefinition = "TEXT")
    private String categoryId;

    @Column(name = "due_day")
    private Integer dueDay;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    // Texto y no @Enumerated: Hibernate generaría un CHECK con los iconos actuales y SQLite
    // no permite ampliarlo sin reconstruir la tabla cuando se añadan otros.
    @Column(name = "icon", nullable = false, length = 20)
    private String icon = FixedExpenseIcon.DEFAULT.name();

    protected FixedExpense() {
    }

    public FixedExpense(String description, BigDecimal originalAmount, MovementCurrency currency) {
        this(null, description, originalAmount, currency);
    }

    public FixedExpense(String id, String description, BigDecimal originalAmount, MovementCurrency currency) {
        super(id);
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getOriginalAmount() {
        return originalAmount;
    }

    public MovementCurrency getCurrency() {
        return currency;
    }

    public String getCategoryId() {
        return categoryId;
    }

    public Integer getDueDay() {
        return dueDay;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public FixedExpenseIcon getIcon() {
        return icon == null || icon.isBlank()
                ? FixedExpenseIcon.DEFAULT
                : FixedExpenseIcon.valueOf(icon);
    }

    /** Un valor nulo deja el registro sin categoría. */
    public void assignCategory(String categoryId) {
        this.categoryId = categoryId;
    }

    /** Un valor nulo deja el gasto fijo sin día de vencimiento. El día guardado no se ajusta al mes. */
    public void assignDueDay(Integer dueDay) {
        this.dueDay = dueDay;
    }

    /** Un valor nulo guarda el icono por defecto ya usado para los gastos fijos. */
    public void assignIcon(FixedExpenseIcon icon) {
        this.icon = (icon == null ? FixedExpenseIcon.DEFAULT : icon).name();
    }

    public void assignSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public void update(String description, BigDecimal originalAmount, MovementCurrency currency) {
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
    }
}
