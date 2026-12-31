package ado.adomoney.movement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "movements")
public class Movement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @Column(name = "period_id")
    private Long periodId;

    @Column(name = "fixed_expense_id")
    private Long fixedExpenseId;

    @Column(name = "category_id")
    private Long categoryId;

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
            Long periodId) {
        this.type = type;
        this.date = date;
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
        this.exchangeRateCop = exchangeRateCop;
        this.amountCop = amountCop;
        this.periodId = periodId;
    }

    public Long getId() {
        return id;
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

    public Long getPeriodId() {
        return periodId;
    }

    public Long getFixedExpenseId() {
        return fixedExpenseId;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    /** Un valor nulo deja el registro sin categoría. */
    public void assignCategory(Long categoryId) {
        this.categoryId = categoryId;
    }

    public void linkFixedExpense(Long fixedExpenseId) {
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
            Long periodId) {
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
