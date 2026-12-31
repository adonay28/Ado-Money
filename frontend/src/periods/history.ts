import type { MovementResponse, PeriodResponse } from "../api";

export interface PeriodTotals {
  income: number;
  expenses: number;
  balance: number;
}

/** Totales en COP por quincena, sumados en centavos para no arrastrar errores de coma flotante. */
export function totalsByPeriod(movements: MovementResponse[]): Map<number, PeriodTotals> {
  const cents = new Map<number, { income: number; expenses: number }>();

  for (const movement of movements) {
    if (movement.periodId === null) continue;
    const entry = cents.get(movement.periodId) ?? { income: 0, expenses: 0 };
    entry[movement.type === "INCOME" ? "income" : "expenses"] += Math.round(movement.amountCop * 100);
    cents.set(movement.periodId, entry);
  }

  return new Map(
    [...cents].map(([periodId, { income, expenses }]) => [
      periodId,
      {
        income: income / 100,
        expenses: expenses / 100,
        balance: (income - expenses) / 100,
      },
    ]),
  );
}

const NO_MOVEMENTS: PeriodTotals = { income: 0, expenses: 0, balance: 0 };

export function previousTotals(
  periods: PeriodResponse[],
  periodId: number,
  totals: Map<number, PeriodTotals>,
): PeriodTotals | null {
  const index = periods.findIndex((period) => period.id === periodId);
  return index > 0 ? (totals.get(periods[index - 1].id) ?? NO_MOVEMENTS) : null;
}

export function balanceTrend(
  periods: PeriodResponse[],
  periodId: number,
  totals: Map<number, PeriodTotals>,
  length = 6,
): number[] {
  const index = periods.findIndex((period) => period.id === periodId);
  return periods
    .slice(Math.max(0, index + 1 - length), index + 1)
    .map((period) => totals.get(period.id)?.balance ?? 0);
}
