import { useState, type FormEvent } from "react";
import {
  createMovement,
  updateMovement,
  type CreateMovementRequest,
  type MovementCurrency,
  type MovementResponse,
  type MovementType,
} from "../api";

interface MovementFormProps {
  onCreated: (movement: MovementResponse) => void;
  initialType?: MovementType;
  initialMovement?: MovementResponse;
  onCancel?: () => void;
}

interface FormState {
  type: MovementType;
  date: string;
  description: string;
  amount: string;
  currency: MovementCurrency;
  rate: string;
}

function today(): string {
  return new Date().toISOString().slice(0, 10);
}

function initialState(type: MovementType, movement?: MovementResponse): FormState {
  if (movement) {
    return {
      type: movement.type,
      date: movement.date,
      description: movement.description,
      amount: String(movement.originalAmount),
      currency: movement.currency,
      rate: movement.exchangeRateCopPerUsd === null ? "" : String(movement.exchangeRateCopPerUsd),
    };
  }

  return {
    type,
    date: today(),
    description: "",
    amount: "",
    currency: "COP",
    rate: "",
  };
}

export default function MovementForm({
  onCreated,
  initialType = "EXPENSE",
  initialMovement,
  onCancel,
}: MovementFormProps) {
  const [form, setForm] = useState<FormState>(() => initialState(initialType, initialMovement));
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  function update<K extends keyof FormState>(key: K, value: FormState[K]): void {
    setForm((current) => ({ ...current, [key]: value }));
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    const payload: CreateMovementRequest = {
      type: form.type,
      date: form.date,
      description: form.description.trim(),
      originalAmount: form.amount,
      currency: form.currency,
      ...(form.currency === "USD" ? { exchangeRateCopPerUsd: form.rate } : {}),
    };

    const save = initialMovement
      ? updateMovement(initialMovement.id, payload)
      : createMovement(payload);

    save
      .then((movement) => {
        onCreated(movement);
        setForm((current) => ({ ...current, description: "", amount: "", rate: "" }));
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo guardar el movimiento");
      })
      .finally(() => setSubmitting(false));
  }

  return (
    <form className="movement-form" onSubmit={handleSubmit}>
      <div className="form-grid">
        <div className="field">
          <label htmlFor="movement-type">Tipo</label>
          <select
            id="movement-type"
            value={form.type}
            onChange={(event) => update("type", event.target.value as MovementType)}
          >
            <option value="EXPENSE">Gasto</option>
            <option value="INCOME">Ingreso</option>
          </select>
        </div>

        <div className="field">
          <label htmlFor="movement-date">Fecha</label>
          <input
            id="movement-date"
            type="date"
            required
            value={form.date}
            onChange={(event) => update("date", event.target.value)}
          />
        </div>

        <div className="field field-full">
          <label htmlFor="movement-description">Descripción</label>
          <input
            id="movement-description"
            type="text"
            required
            maxLength={255}
            placeholder="Ej. Almuerzo, pago freelance"
            value={form.description}
            onChange={(event) => update("description", event.target.value)}
          />
        </div>

        <div className="field">
          <label htmlFor="movement-amount">Importe original</label>
          <input
            id="movement-amount"
            type="number"
            step="any"
            min="0"
            required
            placeholder="0"
            value={form.amount}
            onChange={(event) => update("amount", event.target.value)}
          />
        </div>

        <div className="field">
          <label htmlFor="movement-currency">Moneda</label>
          <select
            id="movement-currency"
            value={form.currency}
            onChange={(event) => update("currency", event.target.value as MovementCurrency)}
          >
            <option value="COP">COP</option>
            <option value="USD">USD</option>
          </select>
        </div>

        {form.currency === "USD" && (
          <div className="field field-full">
            <label htmlFor="movement-rate">Tasa COP por USD</label>
            <input
              id="movement-rate"
              type="number"
              step="any"
              min="0"
              required
              placeholder="Ej. 4000.55"
              value={form.rate}
              onChange={(event) => update("rate", event.target.value)}
            />
            <p className="field-hint">Se captura con este movimiento; no se consulta una tasa externa.</p>
          </div>
        )}
      </div>

      <div className="actions">
        <button className="button" type="submit" disabled={submitting}>
          {submitting ? "Guardando…" : initialMovement ? "Guardar cambios" : "Guardar movimiento"}
        </button>
        {onCancel && (
          <button className="button secondary" type="button" onClick={onCancel} disabled={submitting}>
            Cancelar
          </button>
        )}
        {form.currency === "USD" && (
          <span className="rate-note">El equivalente en COP se calcula con 2 decimales.</span>
        )}
      </div>

      {error && <p className="form-error" role="alert">{error}</p>}
    </form>
  );
}
