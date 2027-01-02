import { useState, type DragEvent } from "react";
import {
  applyFixedExpense,
  deleteMovement,
  type CategoryResponse,
  type FixedExpenseResponse,
  type MovementResponse,
  type MovementType,
  type PeriodResponse,
  type PlanResponse,
} from "../api";
import ConfirmDialog from "../ConfirmDialog";
import ApplyFixedExpenseDialog from "../fixedExpenses/ApplyFixedExpenseDialog";
import FixedExpensesPanel from "../fixedExpenses/FixedExpensesPanel";
import { parseAmountInput } from "../format";
import MovementDialog from "../movements/MovementDialog";
import MovementList from "../movements/MovementList";
import { CalendarIcon, PlusIcon } from "../ui/icons";
import { EmptyState, ErrorState, Skeleton } from "../ui/StateMessage";
import type { Resource } from "../useResource";
import { balanceTrend, previousTotals, type PeriodTotals } from "./history";
import { formatPeriodRangeWithYear } from "./periodFormat";
import SummaryCards from "./SummaryCards";

interface PlanViewProps {
  periods: PeriodResponse[];
  selectedPeriodId: string | null;
  plan: PlanResponse | null;
  loading: boolean;
  error: string;
  totals: Map<string, PeriodTotals> | null;
  fixedExpenses: Resource<FixedExpenseResponse[]>;
  categories: Resource<CategoryResponse[]>;
  onPlanChanged: () => Promise<void>;
  onRetry: () => void;
  onNotify: (message: string) => void;
}

interface DialogState {
  type: MovementType;
  movement?: MovementResponse;
  focusPeriod?: boolean;
}

export default function PlanView({
  periods,
  selectedPeriodId,
  plan,
  loading,
  error,
  totals,
  fixedExpenses,
  categories,
  onPlanChanged,
  onRetry,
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
  const [recentId, setRecentId] = useState<string | null>(null);

  // Al cambiar de quincena se conserva la anterior en pantalla, inactiva, hasta tener la nueva.
  const stale = plan !== null && plan.periodId !== selectedPeriodId;

  const appliedIds = new Set(
    (plan && !stale ? plan.movements : [])
      .filter((movement) => movement.fixedExpenseId !== null)
      .map((movement) => movement.fixedExpenseId as string),
  );

  async function confirmDelete(): Promise<void> {
    if (!pendingDelete) return;

    setDeletingMovement(true);
    setDeleteError("");
    try {
      await deleteMovement(pendingDelete.id);
      await onPlanChanged();
      setPendingDelete(null);
      onNotify("Movimiento eliminado correctamente");
    } catch (cause: unknown) {
      setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar el movimiento");
    } finally {
      setDeletingMovement(false);
    }
  }

  async function submitApply(
    fixedExpense: FixedExpenseResponse,
    rate: string | undefined,
  ): Promise<void> {
    if (!plan || applying) return;

    setApplying(true);
    setApplyError("");
    setActionError("");
    try {
      const movement = await applyFixedExpense(fixedExpense.id, {
        periodId: plan.periodId,
        ...(rate ? { exchangeRateCop: parseAmountInput(rate) } : {}),
      });
      await onPlanChanged();
      setRecentId(movement.id);
      setApplyDialog(null);
      onNotify(`«${fixedExpense.description}» asignado a la quincena`);
    } catch (cause: unknown) {
      const message = cause instanceof Error ? cause.message : "No se pudo asignar el gasto fijo";
      if (rate === undefined) setActionError(message);
      else setApplyError(message);
    } finally {
      setApplying(false);
    }
  }

  function startApply(fixedExpense: FixedExpenseResponse): void {
    if (!plan || stale) {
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

    void submitApply(fixedExpense, undefined);
  }

  function handleDragOver(event: DragEvent<HTMLElement>): void {
    if (!plan || !event.dataTransfer.types.includes("application/x-fixed-expense-id")) return;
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

    const id = event.dataTransfer.getData("application/x-fixed-expense-id");
    const fixedExpense = fixedExpenses.data?.find((item) => item.id === id);
    if (fixedExpense) startApply(fixedExpense);
  }

  function renderPlan() {
    if (error && (!plan || stale)) {
      return (
        <section className="panel">
          <ErrorState title="No se pudo cargar la planificación" message={error} onRetry={onRetry} />
        </section>
      );
    }

    if (!plan) {
      return (
        <section className="panel">
          {loading || selectedPeriodId !== null ? (
            <Skeleton label="Cargando planificación…" rows={7} />
          ) : (
            <EmptyState icon={<CalendarIcon />} title="Todavía no hay quincenas creadas">
              Crea la primera con «Nueva quincena» para empezar a planificar.
            </EmptyState>
          )}
        </section>
      );
    }

    return (
      <div
        className={`plan${dragActive ? " drop-active" : ""}`}
        inert={stale}
        aria-busy={loading}
        onDragOver={handleDragOver}
        onDragLeave={handleDragLeave}
        onDrop={handleDrop}
      >
        {dragActive && (
          <div className="drop-hint" aria-hidden="true">
            Suelta aquí para asignar el gasto a esta quincena
          </div>
        )}

        <SummaryCards
          plan={plan}
          previous={totals ? previousTotals(periods, plan.periodId, totals) : undefined}
          trend={totals ? balanceTrend(periods, plan.periodId, totals) : []}
        />

        {error && (
          <p className="alert" role="alert">
            <span>No se pudo actualizar la quincena: {error}</span>
            <button className="button secondary compact" type="button" onClick={onRetry}>
              Reintentar
            </button>
          </p>
        )}

        <MovementList
          subtitle={formatPeriodRangeWithYear(plan)}
          movements={plan.movements}
          categories={categories.data}
          fixedExpenses={fixedExpenses.data}
          recentId={recentId}
          onEdit={(movement) => setDialog({ type: movement.type, movement })}
          onMove={
            periods.length > 1
              ? (movement) => setDialog({ type: movement.type, movement, focusPeriod: true })
              : undefined
          }
          onDelete={(movement) => {
            setDeleteError("");
            setPendingDelete(movement);
          }}
        />

        <div className="primary-actions">
          <button className="button income" type="button" onClick={() => setDialog({ type: "INCOME" })}>
            <PlusIcon />
            Agregar ingreso
          </button>
          <button className="button expense" type="button" onClick={() => setDialog({ type: "EXPENSE" })}>
            <PlusIcon />
            Agregar gasto
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="workspace">
      <div className="workspace-main">
        {actionError && (
          <p className="alert" role="alert">
            <span>{actionError}</span>
            <button
              className="button secondary compact"
              type="button"
              onClick={() => setActionError("")}
            >
              Entendido
            </button>
          </p>
        )}
        {renderPlan()}
      </div>

      <FixedExpensesPanel
        fixedExpenses={fixedExpenses}
        categories={categories}
        appliedIds={appliedIds}
        canApply={plan !== null && !stale && !applying}
        onApply={startApply}
        onNotify={onNotify}
      />

      {dialog && (
        <MovementDialog
          type={dialog.type}
          movement={dialog.movement}
          periods={periods}
          categories={categories}
          periodId={plan?.periodId}
          focusPeriod={dialog.focusPeriod}
          onClose={() => setDialog(null)}
          onSaved={(saved) => {
            void onPlanChanged();

            if (dialog.movement) {
              const target = periods.find((period) => period.id === saved.periodId);
              onNotify(
                target && saved.periodId !== plan?.periodId
                  ? `Movimiento trasladado a ${formatPeriodRangeWithYear(target)}`
                  : "Movimiento actualizado correctamente",
              );
              return;
            }

            setRecentId(saved.id);
            onNotify(
              saved.type === "INCOME"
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
            setApplyDialog(null);
            setApplyError("");
          }}
          onSubmit={(rate) => void submitApply(applyDialog, rate)}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar movimiento"
          message={`¿Eliminar el movimiento «${pendingDelete.description}»?`}
          busy={deletingMovement}
          error={deleteError}
          onCancel={() => setPendingDelete(null)}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </div>
  );
}
