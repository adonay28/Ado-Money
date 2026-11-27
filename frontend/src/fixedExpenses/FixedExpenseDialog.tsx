import { useEffect, useState, type FormEvent } from "react";
import {
  createFixedExpense,
  updateFixedExpense,
  type CreateFixedExpenseRequest,
  type FixedExpenseResponse,
  type MovementCurrency,
} from "../api";
import { parseAmountInput } from "../format";

interface FixedExpenseDialogProps {
  fixedExpense?: FixedExpenseResponse;
  onClose: () => void;
  onSaved: (message: string) => void;
}

export default function FixedExpenseDialog({ fixedExpense, onClose, onSaved }: FixedExpenseDialogProps) {
  const [description, setDescription] = useState(fixedExpense?.description ?? "");
  const [amount, setAmount] = useState(
    fixedExpense ? String(fixedExpense.originalAmount) : "",
  );
  const [currency, setCurrency] = useState<MovementCurrency>(fixedExpense?.currency ?? "COP");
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

    const payload: CreateFixedExpenseRequest = {
      description: description.trim(),
      originalAmount: parseAmountInput(amount),
      currency,
    };

    const save = fixedExpense
      ? updateFixedExpense(fixedExpense.id, payload)
      : createFixedExpense(payload);

    save
      .then(() => {
        onSaved(
          fixedExpense
            ? "Gasto fijo actualizado correctamente"
            : "Gasto fijo guardado correctamente",
        );
        onClose();
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo guardar el gasto fijo");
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
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="fixed-expense-dialog-title">
        <div className="modal-header">
          <div>
            <p className="label">{fixedExpense ? "Editar gasto fijo" : "Nuevo gasto fijo"}</p>
            <h2 id="fixed-expense-dialog-title">
              {fixedExpense ? "Editar gasto repetible" : "Agregar gasto repetible"}
            </h2>
          </div>
          <button className="icon-button" type="button" aria-label="Cerrar" onClick={onClose}>
            ×
          </button>
        </div>

        <form className="movement-form" onSubmit={handleSubmit}>
          <div className="form-grid">
            <div className="field field-full">
              <label htmlFor="fixed-expense-description">Descripción</label>
              <input
                id="fixed-expense-description"
                type="text"
                required
                maxLength={255}
                placeholder="Ej. Arriendo, internet, gimnasio"
                value={description}
                onChange={(event) => setDescription(event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="fixed-expense-amount">Importe</label>
              <input
                id="fixed-expense-amount"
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
              <label htmlFor="fixed-expense-currency">Moneda</label>
              <select
                id="fixed-expense-currency"
                value={currency}
                onChange={(event) => setCurrency(event.target.value as MovementCurrency)}
              >
                <option value="COP">COP</option>
                <option value="USD">USD</option>
                <option value="EUR">EUR</option>
              </select>
            </div>
          </div>

          {currency !== "COP" && (
            <p className="field-hint">
              La tasa COP por {currency} se pedirá al asignar este gasto a una quincena.
            </p>
          )}

          <div className="actions">
            <button className="button" type="submit" disabled={submitting}>
              {submitting ? "Guardando…" : fixedExpense ? "Guardar cambios" : "Guardar gasto fijo"}
            </button>
            <button className="button secondary" type="button" onClick={onClose} disabled={submitting}>
              Cancelar
            </button>
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}
        </form>
      </div>
    </div>
  );
}
