package ado.adomoney.plan;

import ado.adomoney.movement.Movement;
import ado.adomoney.movement.MovementRepository;
import ado.adomoney.movement.MovementResponse;
import ado.adomoney.movement.MovementType;
import ado.adomoney.period.Period;
import ado.adomoney.period.PeriodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PlanService {

    private final PeriodRepository periodRepository;
    private final MovementRepository movementRepository;

    public PlanService(PeriodRepository periodRepository, MovementRepository movementRepository) {
        this.periodRepository = periodRepository;
        this.movementRepository = movementRepository;
    }

    public PlanResponse getPlan(String periodId) {
        Period period = periodRepository.findByIdAndDeletedAtIsNull(periodId)
                .orElseThrow(() -> new PeriodNotFoundException(periodId));

        List<Movement> movements = movementRepository
                .findByPeriodIdAndDeletedAtIsNullOrderByCreatedAtAsc(period.getId());

        BigDecimal income = sum(movements, MovementType.INCOME);
        BigDecimal expenses = sum(movements, MovementType.EXPENSE);
        BigDecimal balance = income.subtract(expenses).setScale(2, RoundingMode.HALF_UP);

        return new PlanResponse(
                period.getId(),
                period.getStartDate(),
                period.getEndDate(),
                income,
                expenses,
                balance,
                movements.stream().map(this::toResponse).toList());
    }

    private BigDecimal sum(List<Movement> movements, MovementType type) {
        return movements.stream()
                .filter(movement -> movement.getType() == type)
                .map(Movement::getAmountCop)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private MovementResponse toResponse(Movement movement) {
        return new MovementResponse(
                movement.getId(),
                movement.getType(),
                movement.getDate(),
                movement.getDescription(),
                movement.getOriginalAmount(),
                movement.getCurrency(),
                movement.getExchangeRateCop(),
                movement.getAmountCop(),
                movement.getPeriodId(),
                movement.getFixedExpenseId());
    }
}
