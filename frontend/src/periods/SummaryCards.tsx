import type { ReactNode } from "react";
import type { PlanResponse } from "../api";
import { formatCop, formatPercent } from "../format";
import { ArrowDownIcon, ArrowUpIcon, CartIcon, TrendIcon, WalletIcon } from "../ui/icons";
import type { PeriodTotals } from "./history";

interface SummaryCardsProps {
  plan: PlanResponse;
  /** `null` cuando es la primera quincena; `undefined` si no se pudo consultar el historial. */
  previous: PeriodTotals | null | undefined;
  trend: number[];
}

export default function SummaryCards({ plan, previous, trend }: SummaryCardsProps) {
  return (
    <div className="summary">
      <SummaryCard tone="income" title="Ingresos" icon={<WalletIcon />} amount={plan.incomeCop}>
        <Variation current={plan.incomeCop} previous={previous && previous.income} />
      </SummaryCard>
      <SummaryCard tone="expense" title="Gastos" icon={<CartIcon />} amount={plan.expensesCop}>
        <Variation
          current={plan.expensesCop}
          previous={previous && previous.expenses}
          lowerIsBetter
        />
      </SummaryCard>
      <SummaryCard
        tone={plan.balanceCop < 0 ? "balance negative" : "balance"}
        title="Saldo"
        icon={<TrendIcon />}
        amount={plan.balanceCop}
      >
        <Variation current={plan.balanceCop} previous={previous && previous.balance} />
        {trend.length >= 3 && <Sparkline values={trend} />}
      </SummaryCard>
    </div>
  );
}

interface SummaryCardProps {
  tone: string;
  title: string;
  icon: ReactNode;
  amount: number;
  children: ReactNode;
}

export function SummaryCard({ tone, title, icon, amount, children }: SummaryCardProps) {
  return (
    <article className={`summary-card ${tone}`}>
      <h2>
        {icon}
        {title}
        <span className="currency-tag">COP</span>
      </h2>
      <p className="summary-amount">{formatCop(amount)}</p>
      <div className="summary-detail">{children}</div>
    </article>
  );
}

interface VariationProps {
  current: number;
  previous: number | null | undefined;
  lowerIsBetter?: boolean;
}

function Variation({ current, previous, lowerIsBetter = false }: VariationProps) {
  if (previous === undefined) return null;
  if (previous === null) return <span>Sin quincena anterior para comparar</span>;

  const difference = Math.round((current - previous) * 100) / 100;
  if (difference === 0) return <span>Igual que la quincena anterior</span>;

  const improved = lowerIsBetter ? difference < 0 : difference > 0;
  // Un porcentaje sobre una base nula o negativa no significa nada: se muestra la diferencia.
  const change =
    previous > 0
      ? formatPercent((Math.abs(difference) / previous) * 100)
      : formatCop(Math.abs(difference));

  return (
    <span className="variation">
      <strong className={improved ? "better" : "worse"}>
        {difference > 0 ? <ArrowUpIcon /> : <ArrowDownIcon />}
        <span className="sr-only">{difference > 0 ? "Sube" : "Baja"}</span> {change}
      </strong>{" "}
      vs quincena anterior
    </span>
  );
}

function Sparkline({ values }: { values: number[] }) {
  const min = Math.min(...values);
  const range = Math.max(...values) - min || 1;
  const points = values
    .map((value, index) => {
      const x = (index / (values.length - 1)) * 100;
      const y = 36 - ((value - min) / range) * 32;
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(" ");

  return (
    <svg
      className="sparkline"
      viewBox="0 0 100 40"
      preserveAspectRatio="none"
      role="img"
      aria-label={`Saldo de las últimas ${values.length} quincenas: ${values.map(formatCop).join(", ")}`}
    >
      <polyline points={points} vectorEffect="non-scaling-stroke" />
    </svg>
  );
}
