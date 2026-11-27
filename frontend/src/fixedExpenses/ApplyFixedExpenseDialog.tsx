import { useEffect, useState, type FormEvent } from "react";
import type { FixedExpenseResponse } from "../api";
import { formatDecimal } from "../format";

interface ApplyFixedExpenseDialogProps {
  fixedExpense: FixedExpenseResponse;
  submitting: boolean;
  error: string;
  onCancel: () => void;
  onSubmit: (rate: string) => void;
}

export default function ApplyFixedExpenseDialog({
  fixedExpense,
  submitting,
  error,
  onCancel,
  onSubmit,
}: ApplyFixedExpenseDialogProps) {
  const [rate, setRate] = useState("");

  useEffect(() => {
    function handleKey(event: KeyboardEvent): void {
      if (event.key === "Escape") onCancel();
    }

    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [onCancel]);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    onSubmit(rate);
  }

  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCancel();
      }}
    >
      <div className="modal modal-small" role="dialog" aria-modal="true" aria-labelledby="apply-fixed-expense-title">
        <div className="modal-header">
          <div>
            <p className="label">Gasto fijo en {fixedExpense.currency}</p>
            <h2 id="apply-fixed-expense-title">Tasa COP por {fixedExpense.currency}</h2>
          </div>
          <button className="icon-button" type="button" aria-label="Cerrar" onClick={onCancel}>
            ×
          </button>
        </div>

        <p className="apply-summary">
          <strong>{fixedExpense.description}</strong>
          <span>
            {formatDecimal(fixedExpense.originalAmount)} {fixedExpense.currency}
          </span>
        </p>

        <form className="movement-form" onSubmit={handleSubmit}>
          <div className="field">
            <label htmlFor="apply-fixed-expense-rate">Tasa COP por {fixedExpense.currency}</label>
            <input
              id="apply-fixed-expense-rate"
              type="text"
              inputMode="decimal"
              required
              autoFocus
              placeholder="Ej. 4.000,55"
              value={rate}
              onChange={(event) => setRate(event.target.value)}
            />
            <p className="field-hint">
              Se captura al asignar el gasto; no se consulta una tasa externa.
            </p>
          </div>

          <div className="actions">
            <button className="button" type="submit" disabled={submitting}>
              {submitting ? "Asignando…" : "Asignar a la quincena"}
            </button>
            <button className="button secondary" type="button" onClick={onCancel} disabled={submitting}>
              Cancelar
            </button>
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </div>
    </div>
  );
}
