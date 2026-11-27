import { useState } from "react";
import { deleteFixedExpense, type FixedExpenseResponse } from "../api";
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
  const [error, setError] = useState("");
  const [deletingId, setDeletingId] = useState<number | null>(null);

  function openCreate(): void {
    setEditing(undefined);
    setDialogOpen(true);
  }

  function openEdit(fixedExpense: FixedExpenseResponse): void {
    setEditing(fixedExpense);
    setDialogOpen(true);
  }

  function handleDelete(fixedExpense: FixedExpenseResponse): void {
    if (!window.confirm(`¿Eliminar el gasto fijo "${fixedExpense.description}"?`)) return;

    setError("");
    setDeletingId(fixedExpense.id);
    deleteFixedExpense(fixedExpense.id)
      .then(() => {
        onChanged();
        onNotify("Gasto fijo eliminado correctamente");
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo eliminar el gasto fijo");
      })
      .finally(() => setDeletingId(null));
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
        Arrastra un gasto a la quincena visible o pulsa «Agregar».
      </p>

      {fixedExpenses.length === 0 ? (
        <p className="empty">
          Guarda aquí los gastos que repites para asignarlos a cada quincena.
        </p>
      ) : (
        <ul className="fixed-expenses-list">
          {fixedExpenses.map((fixedExpense) => {
            const applied = appliedIds.has(fixedExpense.id);
            const deleting = deletingId === fixedExpense.id;

            return (
              <li
                key={fixedExpense.id}
                className={`fixed-expense-card${applied ? " applied" : ""}${deleting ? " deleting" : ""}`}
                draggable={!deleting}
                onDragStart={(event) => {
                  event.dataTransfer.setData(
                    "application/x-fixed-expense-id",
                    String(fixedExpense.id),
                  );
                  event.dataTransfer.setData("text/plain", String(fixedExpense.id));
                  event.dataTransfer.effectAllowed = "copy";
                }}
              >
                <div className="fixed-expense-info">
                  <strong>{fixedExpense.description}</strong>
                  <span>
                    {formatDecimal(fixedExpense.originalAmount)} {fixedExpense.currency}
                  </span>
                </div>

                {applied && <span className="badge applied">Asignado</span>}

                <div className="fixed-expense-actions">
                  <button
                    className="link-button"
                    type="button"
                    disabled={!canApply || applied || deleting}
                    title={
                      !canApply
                        ? "Crea o selecciona una quincena primero"
                        : applied
                          ? "Ya está asignado a esta quincena"
                          : "Asignar a la quincena visible"
                    }
                    onClick={() => onApply(fixedExpense)}
                  >
                    Agregar
                  </button>
                  <button
                    className="link-button"
                    type="button"
                    disabled={deleting}
                    onClick={() => openEdit(fixedExpense)}
                  >
                    Editar
                  </button>
                  <button
                    className="link-button danger"
                    type="button"
                    disabled={deleting}
                    onClick={() => handleDelete(fixedExpense)}
                  >
                    {deleting ? "Eliminando…" : "Eliminar"}
                  </button>
                </div>
              </li>
            );
          })}
        </ul>
      )}

      {error && <p className="form-error" role="alert">{error}</p>}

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
    </aside>
  );
}
