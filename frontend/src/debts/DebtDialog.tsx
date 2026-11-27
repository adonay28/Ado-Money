import { useEffect, useState, type FormEvent } from "react";
import {
  createDebt,
  updateDebt,
  type CreateDebtRequest,
  type DebtResponse,
  type MovementCurrency,
} from "../api";
import { parseAmountInput } from "../format";

interface DebtDialogProps {
  debt?: DebtResponse;
  onClose: () => void;
  onSaved: (message: string) => void;
}

export default function DebtDialog({ debt, onClose, onSaved }: DebtDialogProps) {
  const [description, setDescription] = useState(debt?.description ?? "");
  const [amount, setAmount] = useState(debt ? String(debt.originalAmount) : "");
  const [currency, setCurrency] = useState<MovementCurrency>(debt?.currency ?? "COP");
  const [rate, setRate] = useState(
    debt?.exchangeRateCop === null || debt?.exchangeRateCop === undefined
      ? ""
      : String(debt.exchangeRateCop),
  );
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    function handleKey(event: KeyboardEvent): void {
      if (event.key === "Escape") onClose();
    }

    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [onClose]);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    const payload: CreateDebtRequest = {
      description: description.trim(),
      originalAmount: parseAmountInput(amount),
      currency,
      ...(currency !== "COP" ? { exchangeRateCop: parseAmountInput(rate) } : {}),
    };

    const save = debt ? updateDebt(debt.id, payload) : createDebt(payload);

    save
      .then(() => {
        onSaved(debt ? "Deuda actualizada correctamente" : "Deuda guardada correctamente");
        onClose();
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo guardar la deuda");
      })
      .finally(() => setSubmitting(false));
  }

  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="debt-dialog-title">
        <div className="modal-header">
          <div>
            <p className="label">{debt ? "Editar deuda" : "Nueva deuda"}</p>
            <h2 id="debt-dialog-title">{debt ? "Editar deuda" : "Agregar deuda"}</h2>
          </div>
          <button className="icon-button" type="button" aria-label="Cerrar" onClick={onClose}>
            ×
          </button>
        </div>

        <form className="movement-form" onSubmit={handleSubmit}>
          <div className="form-grid">
            <div className="field field-full">
              <label htmlFor="debt-description">Descripción</label>
              <input
                id="debt-description"
                type="text"
                required
                maxLength={255}
                placeholder="Ej. Tarjeta de crédito, préstamo con un amigo"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="debt-amount">Importe original</label>
              <input
                id="debt-amount"
                type="text"
                inputMode="decimal"
                required
                placeholder="0"
                value={amount}
                onChange={(event) => setAmount(event.target.value)}
              />
              <p className="field-hint">Miles con punto y decimales con coma.</p>
            </div>

            <div className="field">
              <label htmlFor="debt-currency">Moneda</label>
              <select
                id="debt-currency"
                value={currency}
                onChange={(event) => setCurrency(event.target.value as MovementCurrency)}
              >
                <option value="COP">COP</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
            </div>

            {currency !== "COP" && (
              <div className="field field-full">
                <label htmlFor="debt-rate">Tasa COP por {currency}</label>
                <input
                  id="debt-rate"
                  type="text"
                  inputMode="decimal"
                  required
                  placeholder="Ej. 4.000,55"
                  value={rate}
                  onChange={(event) => setRate(event.target.value)}
                />
                <p className="field-hint">Se captura con esta deuda; no se consulta una tasa externa.</p>
              </div>
            )}
          </div>

          <div className="actions">
            <button className="button" type="submit" disabled={submitting}>
              {submitting ? "Guardando…" : debt ? "Guardar cambios" : "Guardar deuda"}
            </button>
            <button className="button secondary" type="button" onClick={onClose} disabled={submitting}>
              Cancelar
            </button>
            {currency !== "COP" && (
              <span className="rate-note">El equivalente en COP se calcula con 2 decimales.</span>
            )}
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </div>
    </div>
  );
}
