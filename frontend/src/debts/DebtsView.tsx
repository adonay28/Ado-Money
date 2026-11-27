import { useState } from "react";
import { deleteDebt, type DebtResponse } from "../api";
import { formatCop, formatDecimal } from "../format";
import DebtDialog from "./DebtDialog";

interface DebtsViewProps {
  debts: DebtResponse[];
  onChanged: () => void;
  onNotify: (message: string) => void;
}

export default function DebtsView({ debts, onChanged, onNotify }: DebtsViewProps) {
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<DebtResponse | undefined>(undefined);
  const [error, setError] = useState("");
  const [deletingId, setDeletingId] = useState<number | null>(null);

  const totalCop = debts.reduce((total, debt) => total + debt.amountCop, 0);

  function openCreate(): void {
    setEditing(undefined);
    setDialogOpen(true);
  }

  function openEdit(debt: DebtResponse): void {
    setEditing(debt);
    setDialogOpen(true);
  }

  function handleDelete(debt: DebtResponse): void {
    if (!window.confirm(`¿Eliminar la deuda "${debt.description}"?`)) return;

    setError("");
    setDeletingId(debt.id);
    deleteDebt(debt.id)
      .then(() => {
        onChanged();
        onNotify("Deuda eliminada correctamente");
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo eliminar la deuda");
      })
      .finally(() => setDeletingId(null));
  }

  return (
    <section className="panel debts" aria-labelledby="debts-title">
      <div className="plan-header">
        <div>
          <p className="label">Recordatorio</p>
          <h2 id="debts-title">Deudas</h2>
        </div>
        <button className="button" type="button" onClick={openCreate}>
          + Nueva deuda
        </button>
      </div>

      <p className="panel-hint">
        Guarda aquí las deudas que quieres recordar. El equivalente en COP se calcula con la tasa
        que capturas al registrar cada deuda.
      </p>

      <div className="debts-total">
        <p className="label">Total en COP</p>
        <h3>{formatCop(totalCop)}</h3>
      </div>

      {debts.length === 0 ? (
        <p className="empty">Todavía no has registrado deudas. Agrega la primera para empezar.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Descripción</th>
                <th>Importe original</th>
                <th>Tasa COP</th>
                <th>Equivalente COP</th>
                <th>Acciones</th>
              </tr>
            </thead>
            <tbody>
              {debts.map((debt) => {
                const deleting = deletingId === debt.id;

                return (
                  <tr key={debt.id} className={deleting ? "deleting" : undefined}>
                    <td>{debt.description}</td>
                    <td>
                      {formatDecimal(debt.originalAmount)} {debt.currency}
                    </td>
                    <td>
                      {debt.exchangeRateCop === null
                        ? "—"
                        : `${formatDecimal(debt.exchangeRateCop)} COP/${debt.currency}`}
                    </td>
                    <td className="amount-cop">{formatCop(debt.amountCop)}</td>
                    <td>
                      <div className="row-actions">
                        <button
                          className="link-button row-action-button"
                          type="button"
                          disabled={deleting}
                          aria-label={`Editar deuda ${debt.description}`}
                          title="Editar"
                          onClick={() => openEdit(debt)}
                        >
                          <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                            <path d="M12 20h9" />
                            <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L8 18l-4 1 1-4Z" />
                          </svg>
                        </button>
                        <button
                          className="link-button danger row-action-button"
                          type="button"
                          disabled={deleting}
                          aria-label={`Eliminar deuda ${debt.description}`}
                          title={deleting ? "Eliminando…" : "Eliminar"}
                          onClick={() => handleDelete(debt)}
                        >
                          <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                            <path d="M3 6h18" />
                            <path d="M8 6V4h8v2" />
                            <path d="m19 6-1 14H6L5 6" />
                            <path d="M10 11v5M14 11v5" />
                          </svg>
                        </button>
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {error && <p className="form-error" role="alert">{error}</p>}

      {dialogOpen && (
        <DebtDialog
          debt={editing}
          onClose={() => setDialogOpen(false)}
          onSaved={(message) => {
            onChanged();
            onNotify(message);
          }}
        />
      )}
    </section>
  );
}
