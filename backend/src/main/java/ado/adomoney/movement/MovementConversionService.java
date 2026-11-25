package ado.adomoney.movement;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class MovementConversionService {

    private static final int COP_SCALE = 2;

    public BigDecimal toCop(
            BigDecimal originalAmount,
            MovementCurrency currency,
            BigDecimal exchangeRateCopPerUsd) {
        if (originalAmount == null) {
            throw new IllegalArgumentException("El importe es obligatorio");
        }
        if (originalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El importe debe ser mayor que cero");
        }
        if (currency == null) {
            throw new IllegalArgumentException("La moneda es obligatoria");
        }

        return switch (currency) {
            case COP -> originalAmount.setScale(COP_SCALE, RoundingMode.HALF_UP);
            case USD -> {
                validateRate(exchangeRateCopPerUsd);
                yield originalAmount.multiply(exchangeRateCopPerUsd)
                        .setScale(COP_SCALE, RoundingMode.HALF_UP);
            }
        };
    }

    private void validateRate(BigDecimal rate) {
        if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "La tasa COP por USD es obligatoria y debe ser mayor que cero");
        }
    }
}
