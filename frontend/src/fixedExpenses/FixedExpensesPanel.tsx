import { useState } from "react";
import { deleteFixedExpense, type FixedExpenseResponse } from "../api";
import ConfirmDialog from "../ConfirmDialog";
import { formatDecimal } from "../format";
import FixedExpenseDialog from "./FixedExpenseDialog";

interface FixedExpensesPanelProps {
  fixedExpenses: FixedExpenseResponse[];
  appliedIds: Set<number>;
  canApply: boolean;
  onApply: (fixedExpense: FixedExpenseResponse) => void;
  onChanged: () => void;
  onNotify: (message: string) => void;
}

export default function FixedExpensesPanel({
  fixedExpenses,
  appliedIds,
  canApply,
  onApply,
  onChanged,
  onNotify,
}: FixedExpensesPanelProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<FixedExpenseResponse | undefined>(undefined);
  const [pendingDelete, setPendingDelete] = useState<FixedExpenseResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");

  function openCreate(): void {
    setEditing(undefined);
    setDialogOpen(true);
  }

  function openEdit(fixedExpense: FixedExpenseResponse): void {
    setEditing(fixedExpense);
    setDialogOpen(true);
  }

  function requestDelete(fixedExpense: FixedExpenseResponse): void {
    setDeleteError("");
    setPendingDelete(fixedExpense);
  }

  function confirmDelete(): void {
    if (!pendingDelete) return;

    setDeleting(true);
    setDeleteError("");
    deleteFixedExpense(pendingDelete.id)
      .then(() => {
        setPendingDelete(null);
        onChanged();
        onNotify("Gasto fijo eliminado correctamente");
      })
      .catch((cause: unknown) => {
        setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar el gasto fijo");
      })
      .finally(() => setDeleting(false));
  }

  return (
    <aside className="panel fixed-expenses" aria-labelledby="fixed-expenses-title">
      <div className="fixed-expenses-header">
        <div>
          <p className="label">Gastos repetibles</p>
          <h2 id="fixed-expenses-title">Gastos fijos</h2>
        </div>
        <button className="button compact" type="button" onClick={openCreate}>
          + Nuevo
        </button>
      </div>

      <p className="fixed-expenses-hint">
        Arrastra un gasto a la quincena visible o pulsa «Agregar a planificación actual».
      </p>

      {fixedExpenses.length === 0 ? (
        <p className="empty">
          Guarda aquí los gastos que repites para asignarlos a cada quincena.
        </p>
      ) : (
        <ul className="fixed-expenses-list">
          {fixedExpenses.map((fixedExpense) => {
            const applied = appliedIds.has(fixedExpense.id);

            return (
              <li
                key={fixedExpense.id}
                className="fixed-expense-card"
                draggable
                onDragStart={(event) => {
                  event.dataTransfer.setData(
                    "application/x-fixed-expense-id",
                    String(fixedExpense.id),
                  );
                  event.dataTransfer.setData("text/plain", String(fixedExpense.id));
                  event.dataTransfer.effectAllowed = "copy";
                }}
              >
                <div className="fixed-expense-top">
                  <div className="fixed-expense-info">
                    <strong>{fixedExpense.description}</strong>
                    <span>
                      {formatDecimal(fixedExpense.originalAmount)} {fixedExpense.currency}
                    </span>
                  </div>

                  <div className="fixed-expense-actions">
                    <button
                      className="icon-action"
                      type="button"
                      title="Editar"
                      aria-label={`Editar ${fixedExpense.description}`}
                      onClick={() => openEdit(fixedExpense)}
                    >
                      <PencilIcon />
                    </button>
                    <button
                      className="icon-action danger"
                      type="button"
                      title="Eliminar"
                      aria-label={`Eliminar ${fixedExpense.description}`}
                      onClick={() => requestDelete(fixedExpense)}
                    >
                      <TrashIcon />
                    </button>
                  </div>
                </div>

                <button
                  className="link-button fixed-expense-assign"
                  type="button"
                  disabled={!canApply || applied}
                  title={
                    !canApply
                      ? "Crea o selecciona una quincena primero"
                      : applied
                        ? "Ya está asignado a esta quincena"
                        : "Agregar a la planificación actual"
                  }
                  onClick={() => onApply(fixedExpense)}
                >
                  Agregar a planificación actual
                </button>
              </li>
            );
          })}
        </ul>
      )}

      {dialogOpen && (
        <FixedExpenseDialog
          fixedExpense={editing}
          onClose={() => setDialogOpen(false)}
          onSaved={(message) => {
            onChanged();
            onNotify(message);
          }}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar gasto fijo"
          message={`¿Eliminar el gasto fijo «${pendingDelete.description}»? Los movimientos ya asignados no se eliminarán.`}
          confirmLabel="Eliminar"
          danger
          busy={deleting}
          error={deleteError}
          onCancel={() => {
            if (deleting) return;
            setPendingDelete(null);
            setDeleteError("");
          }}
          onConfirm={confirmDelete}
        />
      )}
    </aside>
  );
}

function PencilIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  );
}

function TrashIcon() {
  return (
    <svg
      width="16"
      height="16"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d="M3 6h18" />
      <path d="M8 6V4h8v2" />
      <path d="M19 6l-1 14H6L5 6" />
      <path d="M10 11v6" />
      <path d="M14 11v6" />
    </svg>
  );
}
