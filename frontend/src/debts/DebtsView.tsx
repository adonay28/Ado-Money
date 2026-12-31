import { useState } from "react";
import { deleteDebt, type DebtResponse } from "../api";
import ConfirmDialog from "../ConfirmDialog";
import { formatCop, formatOriginal, formatRate } from "../format";
import { SummaryCard } from "../periods/SummaryCards";
import { CardIcon, CoinsIcon, PencilIcon, PlusIcon, TrashIcon, WalletIcon } from "../ui/icons";
import { EmptyState, ErrorState, Skeleton } from "../ui/StateMessage";
import type { Resource } from "../useResource";
import DebtDialog from "./DebtDialog";

interface DebtsViewProps {
  debts: Resource<DebtResponse[]>;
  onRetry: () => void;
  onNotify: (message: string) => void;
}

function sumCop(debts: DebtResponse[]): number {
  return debts.reduce((total, debt) => total + Math.round(debt.amountCop * 100), 0) / 100;
}

function countLabel(count: number): string {
  return `${count} ${count === 1 ? "deuda" : "deudas"}`;
}

export default function DebtsView({ debts, onRetry, onNotify }: DebtsViewProps) {
  const [dialog, setDialog] = useState<{ debt?: DebtResponse } | null>(null);
  const [pendingDelete, setPendingDelete] = useState<DebtResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const { data, error, reload } = debts;

  async function confirmDelete(): Promise<void> {
    if (!pendingDelete) return;

    setDeleting(true);
    setDeleteError("");
    try {
      await deleteDebt(pendingDelete.id);
      await reload();
      setPendingDelete(null);
      onNotify("Deuda eliminada correctamente");
    } catch (cause: unknown) {
      setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar la deuda");
    } finally {
      setDeleting(false);
    }
  }

  if (!data) {
    return (
      <section className="panel debts-view">
        {error ? (
          <ErrorState title="No se pudieron cargar las deudas" message={error} onRetry={onRetry} />
        ) : (
          <Skeleton label="Cargando deudas…" rows={6} />
        )}
      </section>
    );
  }

  const inPesos = data.filter((debt) => debt.currency === "COP");
  const foreign = data.filter((debt) => debt.currency !== "COP");

  return (
    <div className="debts-view">
      <div className="summary">
        <SummaryCard tone="expense" title="Total de deudas" icon={<CardIcon />} amount={sumCop(data)}>
          <span>{countLabel(data.length)}</span>
        </SummaryCard>
        <SummaryCard tone="neutral" title="En pesos" icon={<WalletIcon />} amount={sumCop(inPesos)}>
          <span>{countLabel(inPesos.length)}</span>
        </SummaryCard>
        <SummaryCard
          tone="neutral"
          title="En otras monedas"
          icon={<CoinsIcon />}
          amount={sumCop(foreign)}
        >
          <span>{countLabel(foreign.length)}, con la tasa guardada en cada una</span>
        </SummaryCard>
      </div>

      {error && (
        <p className="alert" role="alert">
          <span>No se pudieron actualizar las deudas: {error}</span>
          <button className="button secondary compact" type="button" onClick={onRetry}>
            Reintentar
          </button>
        </p>
      )}

      <section className="panel" aria-labelledby="debts-title">
        <header className="panel-header">
          <div>
            <h2 id="debts-title">Deudas</h2>
            <p>Un recordatorio de lo que debes; no afecta el saldo de las quincenas.</p>
          </div>
        </header>

        {data.length === 0 ? (
          <EmptyState icon={<CardIcon />} title="Todavía no has registrado deudas">
            Agrega la primera con el botón de abajo.
          </EmptyState>
        ) : (
          <table className="data-table debts-table">
            <thead>
              <tr>
                <th scope="col">Descripción</th>
                <th scope="col" className="numeric">Importe original</th>
                <th scope="col" className="numeric">Tasa</th>
                <th scope="col" className="numeric">Equivalente en COP</th>
                <th scope="col" className="numeric">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {data.map((debt) => (
                <tr key={debt.id} className={debt.currency === "COP" ? "in-cop" : undefined}>
                  <td className="cell-main">
                    <div className="concept">
                      <span className="concept-icon expense">
                        <CardIcon />
                      </span>
                      <span className="concept-name" title={debt.description}>
                        {debt.description}
                      </span>
                    </div>
                  </td>
                  <td className="cell-original numeric">
                    {formatOriginal(debt.originalAmount, debt.currency)}
                  </td>
                  <td className="cell-rate numeric">
                    {debt.exchangeRateCop === null
                      ? "—"
                      : formatRate(debt.exchangeRateCop, debt.currency)}
                  </td>
                  <td className="cell-amount numeric">
                    <strong className="amount">{formatCop(debt.amountCop)}</strong>
                  </td>
                  <td className="cell-actions">
                    <div className="row-actions">
                      <button
                        className="icon-button ghost"
                        type="button"
                        aria-label={`Editar deuda ${debt.description}`}
                        title="Editar"
                        onClick={() => setDialog({ debt })}
                      >
                        <PencilIcon />
                      </button>
                      <button
                        className="icon-button ghost danger"
                        type="button"
                        aria-label={`Eliminar deuda ${debt.description}`}
                        title="Eliminar"
                        onClick={() => {
                          setDeleteError("");
                          setPendingDelete(debt);
                        }}
                      >
                        <TrashIcon />
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      <div className="primary-actions single">
        <button className="button expense" type="button" onClick={() => setDialog({})}>
          <PlusIcon />
          Agregar deuda
        </button>
      </div>

      {dialog && (
        <DebtDialog
          debt={dialog.debt}
          onClose={() => setDialog(null)}
          onSaved={(message) => {
            void reload();
            onNotify(message);
          }}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar deuda"
          message={`¿Eliminar la deuda «${pendingDelete.description}»?`}
          busy={deleting}
          error={deleteError}
          onCancel={() => setPendingDelete(null)}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </div>
  );
}
