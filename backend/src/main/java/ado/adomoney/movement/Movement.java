package ado.adomoney.movement;

import ado.adomoney.persistence.SyncEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "movements")
public class Movement extends SyncEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private MovementType type;

    @Column(name = "date")
    private LocalDate date;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "original_amount", nullable = false, precision = 38, scale = 18)
    private BigDecimal originalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency", nullable = false, length = 10)
    private MovementCurrency currency;

    // Nombre histórico de la columna: guarda la tasa COP de USD o EUR.
    @Column(name = "exchange_rate_cop_per_usd", precision = 38, scale = 18)
    private BigDecimal exchangeRateCop;

    @Column(name = "amount_cop", nullable = false, precision = 38, scale = 2)
    private BigDecimal amountCop;

    @Column(name = "period_id", length = 36, columnDefinition = "TEXT")
    private String periodId;

    @Column(name = "fixed_expense_id", length = 36, columnDefinition = "TEXT")
    private String fixedExpenseId;

    @Column(name = "category_id", length = 36, columnDefinition = "TEXT")
    private String categoryId;

    protected Movement() {
    }

    public Movement(
            MovementType type,
            LocalDate date,
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop,
            String periodId) {
        this(null, type, date, description, originalAmount, currency, exchangeRateCop, amountCop, periodId);
    }

    public Movement(
            String id,
            MovementType type,
            LocalDate date,
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop,
            String periodId) {
        super(id);
        this.type = type;
        this.date = date;
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
        this.exchangeRateCop = exchangeRateCop;
        this.amountCop = amountCop;
        this.periodId = periodId;
    }

    public MovementType getType() {
        return type;
    }

    public LocalDate getDate() {
        return date;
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

    public BigDecimal getExchangeRateCop() {
        return exchangeRateCop;
    }

    public BigDecimal getAmountCop() {
        return amountCop;
    }

    public String getPeriodId() {
        return periodId;
    }

    public String getFixedExpenseId() {
        return fixedExpenseId;
    }

    public String getCategoryId() {
        return categoryId;
    }

    /** Un valor nulo deja el registro sin categoría. */
    public void assignCategory(String categoryId) {
        this.categoryId = categoryId;
    }

    public void linkFixedExpense(String fixedExpenseId) {
        this.fixedExpenseId = fixedExpenseId;
    }

    public void update(
            MovementType type,
            LocalDate date,
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop,
            String periodId) {
        this.type = type;
        this.date = date;
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
        this.exchangeRateCop = exchangeRateCop;
        this.amountCop = amountCop;
        this.periodId = periodId;
    }
}
