import { useState } from "react";
import { deleteMovement, type MovementResponse, type MovementType, type PlanResponse } from "../api";
import MovementDialog from "../movements/MovementDialog";
import MovementList from "../movements/MovementList";
import { formatPeriodRange } from "./periodFormat";

interface PlanViewProps {
  plan: PlanResponse | null;
  loading: boolean;
  error: string;
  onMovementCreated: () => void;
}

const copFormatter = new Intl.NumberFormat("es-CO", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function formatCop(value: number): string {
  return copFormatter.format(value);
}

interface DialogState {
  type: MovementType;
  movement?: MovementResponse;
}

export default function PlanView({ plan, loading, error, onMovementCreated }: PlanViewProps) {
  const [dialog, setDialog] = useState<DialogState | null>(null);
  const [actionError, setActionError] = useState("");

  function handleDelete(movement: MovementResponse): void {
    if (!window.confirm(`¿Eliminar el movimiento "${movement.description}"?`)) return;

    setActionError("");
    deleteMovement(movement.id)
      .then(onMovementCreated)
      .catch((cause: unknown) => {
        setActionError(cause instanceof Error ? cause.message : "No se pudo eliminar el movimiento");
      });
  }

  if (!plan) {
    return (
      <section className="panel plan-empty">
        <p className="label">Planificación</p>
        <h2>Todavía no hay quincenas creadas</h2>
        <p>Crea la primera quincena desde el menú superior para empezar a planificar.</p>
      </section>
    );
  }

  return (
    <section className="panel plan">
      <div className="plan-header">
        <div>
          <p className="label">Planificación actual</p>
          <h2>{formatPeriodRange(plan.startDate, plan.endDate)}</h2>
        </div>
        <div className="plan-actions">
          <button className="button income" type="button" onClick={() => setDialog({ type: "INCOME" })}>
            + Agregar ingreso
          </button>
          <button className="button expense" type="button" onClick={() => setDialog({ type: "EXPENSE" })}>
            + Agregar gasto
          </button>
        </div>
      </div>

      <div className="plan-summary">
        <article>
          <p className="label">Ingresos</p>
          <h3>{formatCop(plan.incomeCop)}</h3>
        </article>
        <article>
          <p className="label">Gastos</p>
          <h3>{formatCop(plan.expensesCop)}</h3>
        </article>
        <article>
          <p className="label">Saldo</p>
          <h3 className={plan.balanceCop < 0 ? "balance negative" : "balance"}>
            {formatCop(plan.balanceCop)}
          </h3>
        </article>
      </div>

      {loading && <p className="plan-status">Actualizando planificación…</p>}
      {error && <p className="form-error" role="alert">{error}</p>}
      {actionError && <p className="form-error" role="alert">{actionError}</p>}

      <h3 className="movements-title">Movimientos de la quincena</h3>
      <MovementList
        movements={plan.movements}
        onEdit={(movement) => setDialog({ type: movement.type, movement })}
        onDelete={handleDelete}
      />

      {dialog && (
        <MovementDialog
          type={dialog.type}
          movement={dialog.movement}
          onClose={() => setDialog(null)}
          onCreated={onMovementCreated}
        />
      )}
    </section>
  );
}
