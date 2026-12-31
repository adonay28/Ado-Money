package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementCurrency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "fixed_expenses")
public class FixedExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "original_amount", nullable = false, precision = 38, scale = 18)
    private BigDecimal originalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency", nullable = false, length = 10)
    private MovementCurrency currency;

    @Column(name = "category_id")
    private Long categoryId;

    protected FixedExpense() {
    }

    public FixedExpense(String description, BigDecimal originalAmount, MovementCurrency currency) {
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
    }

    public Long getId() {
        return id;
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

    public Long getCategoryId() {
        return categoryId;
    }

    /** Un valor nulo deja el registro sin categoría. */
    public void assignCategory(Long categoryId) {
        this.categoryId = categoryId;
    }

    public void update(String description, BigDecimal originalAmount, MovementCurrency currency) {
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
    }
}
