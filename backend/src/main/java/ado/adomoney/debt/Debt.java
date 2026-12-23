package ado.adomoney.debt;

import ado.adomoney.movement.MovementCurrency;
import ado.adomoney.persistence.SyncEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "debts")
public class Debt extends SyncEntity {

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

    protected Debt() {
    }

    public Debt(
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop) {
        this(null, description, originalAmount, currency, exchangeRateCop, amountCop);
    }

    public Debt(
            String id,
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop) {
        super(id);
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
        this.exchangeRateCop = exchangeRateCop;
        this.amountCop = amountCop;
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

    public void update(
            String description,
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCop,
            BigDecimal amountCop) {
        this.description = description;
        this.originalAmount = originalAmount;
        this.currency = currency;
        this.exchangeRateCop = exchangeRateCop;
        this.amountCop = amountCop;
    }
}
