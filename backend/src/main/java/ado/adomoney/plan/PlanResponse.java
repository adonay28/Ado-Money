package ado.adomoney.plan;

import ado.adomoney.movement.MovementResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlanResponse(
        String periodId,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal incomeCop,
        BigDecimal expensesCop,
        BigDecimal balanceCop,
        List<MovementResponse> movements) {
}
