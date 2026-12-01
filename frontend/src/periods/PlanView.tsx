import { useState, type DragEvent } from "react";
import {
  applyFixedExpense,
  deleteMovement,
  type FixedExpenseResponse,
  type MovementResponse,
  type MovementType,
  type PeriodResponse,
  type PlanResponse,
} from "../api";
import ApplyFixedExpenseDialog from "../fixedExpenses/ApplyFixedExpenseDialog";
import FixedExpensesPanel from "../fixedExpenses/FixedExpensesPanel";
import ConfirmDialog from "../ConfirmDialog";
import MovementDialog from "../movements/MovementDialog";
import MovementList from "../movements/MovementList";
import { formatCop, parseAmountInput } from "../format";
import { formatPeriodRange, formatPeriodYear } from "./periodFormat";

interface PlanViewProps {
  periods: PeriodResponse[];
  plan: PlanResponse | null;
  loading: boolean;
  error: string;
  fixedExpenses: FixedExpenseResponse[];
  onFixedExpensesChanged: () => void;
  onMovementCreated: () => void;
  onNotify: (message: string) => void;
}

interface DialogState {
  type: MovementType;
  movement?: MovementResponse;
}

export default function PlanView({
  periods,
  plan,
  loading,
  error,
  fixedExpenses,
  onFixedExpensesChanged,
  onMovementCreated,
  onNotify,
}: PlanViewProps) {
  const [dialog, setDialog] = useState<DialogState | null>(null);
  const [actionError, setActionError] = useState("");
  const [pendingDelete, setPendingDelete] = useState<MovementResponse | null>(null);
  const [deleteError, setDeleteError] = useState("");
  const [deletingMovement, setDeletingMovement] = useState(false);
  const [dragActive, setDragActive] = useState(false);
  const [applyDialog, setApplyDialog] = useState<FixedExpenseResponse | null>(null);
  const [applyError, setApplyError] = useState("");
  const [applying, setApplying] = useState(false);

  const appliedIds = new Set(
    (plan?.movements ?? [])
      .filter((movement) => movement.fixedExpenseId !== null)
      .map((movement) => movement.fixedExpenseId as number),
  );

  function handleDelete(movement: MovementResponse): void {
    setDeleteError("");
    setPendingDelete(movement);
  }

  function confirmDelete(): void {
    if (!pendingDelete) return;

    setDeletingMovement(true);
    setDeleteError("");
    deleteMovement(pendingDelete.id)
      .then(() => {
        setPendingDelete(null);
        onMovementCreated();
        onNotify("Movimiento eliminado correctamente");
      })
      .catch((cause: unknown) => {
        setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar el movimiento");
      })
      .finally(() => setDeletingMovement(false));
  }

  function submitApply(
    fixedExpense: FixedExpenseResponse,
    rate: string | undefined,
    reportToDialog: boolean,
  ): void {
    if (!plan) return;

    setApplying(true);
    setApplyError("");
    setActionError("");

    applyFixedExpense(fixedExpense.id, {
      periodId: plan.periodId,
      ...(rate ? { exchangeRateCop: parseAmountInput(rate) } : {}),
    })
      .then(() => {
        setApplyDialog(null);
        onMovementCreated();
        onNotify(`«${fixedExpense.description}» asignado a la quincena`);
      })
      .catch((cause: unknown) => {
        const message =
          cause instanceof Error ? cause.message : "No se pudo asignar el gasto fijo";
        if (reportToDialog) setApplyError(message);
        else setActionError(message);
      })
      .finally(() => setApplying(false));
  }

  function startApply(fixedExpense: FixedExpenseResponse): void {
    if (!plan) {
      setActionError("Crea o selecciona una quincena antes de asignar un gasto fijo");
      return;
    }

    if (appliedIds.has(fixedExpense.id)) {
      setActionError(`«${fixedExpense.description}» ya está asignado a esta quincena`);
      return;
    }

    if (fixedExpense.currency !== "COP") {
      setApplyError("");
      setApplyDialog(fixedExpense);
      return;
    }

    submitApply(fixedExpense, undefined, false);
  }

  function handleDragOver(event: DragEvent<HTMLElement>): void {
    if (!plan) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = "copy";
    setDragActive(true);
  }

  function handleDragLeave(event: DragEvent<HTMLElement>): void {
    const next = event.relatedTarget as Node | null;
    if (next && event.currentTarget.contains(next)) return;
    setDragActive(false);
  }

  function handleDrop(event: DragEvent<HTMLElement>): void {
    event.preventDefault();
    setDragActive(false);

    const raw =
      event.dataTransfer.getData("application/x-fixed-expense-id") ||
      event.dataTransfer.getData("text/plain");
    if (!raw) return;

    const id = Number(raw);
    if (!Number.isInteger(id)) return;

    const fixedExpense = fixedExpenses.find((item) => item.id === id);
    if (fixedExpense) startApply(fixedExpense);
  }

  return (
    <div className="workspace">
      <div className="workspace-main">
        {plan ? (
          <section
            className={`panel plan${dragActive ? " drop-active" : ""}`}
            onDragOver={handleDragOver}
            onDragLeave={handleDragLeave}
            onDrop={handleDrop}
          >
            {dragActive && (
              <div className="drop-hint" aria-hidden="true">
                Suelta aquí para asignar el gasto a esta quincena
              </div>
            )}

            <div className="plan-header">
              <div>
                <p className="label">
                  Planificación actual
                  <span className="period-year">Año {formatPeriodYear(plan.startDate)}</span>
                </p>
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
          </section>
        ) : (
          <section className="panel plan-empty">
            <p className="label">Planificación</p>
            <h2>Todavía no hay quincenas creadas</h2>
            <p>Crea la primera quincena desde el menú superior para empezar a planificar.</p>
            {actionError && <p className="form-error" role="alert">{actionError}</p>}
          </section>
        )}
      </div>

      <FixedExpensesPanel
        fixedExpenses={fixedExpenses}
        appliedIds={appliedIds}
        canApply={plan !== null}
        onApply={startApply}
        onChanged={onFixedExpensesChanged}
        onNotify={onNotify}
      />

      {dialog && (
        <MovementDialog
          type={dialog.type}
          movement={dialog.movement}
          periods={periods}
          periodId={plan?.periodId}
          onClose={() => setDialog(null)}
          onCreated={(movement) => {
            onMovementCreated();
            onNotify(
              dialog.movement
                ? "Movimiento actualizado correctamente"
                : movement.type === "INCOME"
                  ? "Ingreso guardado correctamente"
                  : "Gasto guardado correctamente",
            );
          }}
        />
      )}

      {applyDialog && (
        <ApplyFixedExpenseDialog
          fixedExpense={applyDialog}
          submitting={applying}
          error={applyError}
          onCancel={() => {
            if (applying) return;
            setApplyDialog(null);
            setApplyError("");
          }}
          onSubmit={(rate) => submitApply(applyDialog, rate, true)}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar movimiento"
          message={`¿Eliminar el movimiento «${pendingDelete.description}»?`}
          confirmLabel="Eliminar"
          danger
          busy={deletingMovement}
          error={deleteError}
          onCancel={() => {
            if (deletingMovement) return;
            setPendingDelete(null);
            setDeleteError("");
          }}
          onConfirm={confirmDelete}
        />
      )}
    </div>
  );
}
