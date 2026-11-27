import { useState, type FormEvent } from "react";
import {
  createMovement,
  updateMovement,
  type CreateMovementRequest,
  type MovementCurrency,
  type MovementResponse,
  type MovementType,
  type PeriodResponse,
} from "../api";
import { parseAmountInput } from "../format";
import { formatPeriodRange } from "../periods/periodFormat";

interface MovementFormProps {
  onCreated: (movement: MovementResponse) => void;
  initialType?: MovementType;
  initialMovement?: MovementResponse;
  periods: PeriodResponse[];
  periodId?: number;
  onCancel?: () => void;
}

interface FormState {
  type: MovementType;
  date: string;
  description: string;
  amount: string;
  currency: MovementCurrency;
  rate: string;
  periodId: string;
}

function initialState(type: MovementType, movement?: MovementResponse, periodId?: number): FormState {
  if (movement) {
    return {
      type: movement.type,
      date: movement.date ?? "",
      description: movement.description,
      amount: String(movement.originalAmount),
      currency: movement.currency,
      rate: movement.exchangeRateCop === null ? "" : String(movement.exchangeRateCop),
      periodId: String(movement.periodId ?? periodId ?? ""),
    };
  }

  return {
    type,
    date: "",
    description: "",
    amount: "",
    currency: "COP",
    rate: "",
    periodId: String(periodId ?? ""),
  };
}

export default function MovementForm({
  onCreated,
  initialType = "EXPENSE",
  initialMovement,
  periods,
  periodId,
  onCancel,
}: MovementFormProps) {
  const [form, setForm] = useState<FormState>(() => initialState(initialType, initialMovement, periodId));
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
      ...(form.date ? { date: form.date } : {}),
      description: form.description.trim(),
      originalAmount: parseAmountInput(form.amount),
      currency: form.currency,
      ...(form.currency !== "COP" ? { exchangeRateCop: parseAmountInput(form.rate) } : {}),
      periodId: form.periodId ? Number(form.periodId) : undefined,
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
          <label htmlFor="movement-date">Fecha (opcional)</label>
          <input
            id="movement-date"
            type="date"
            value={form.date}
            onChange={(event) => update("date", event.target.value)}
          />
          <p className="field-hint">Si la dejas vacía, quedará asociado a esta quincena.</p>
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
            type="text"
            inputMode="decimal"
            required
            placeholder="0"
            value={form.amount}
            onChange={(event) => update("amount", event.target.value)}
          />
          <p className="field-hint">Miles con punto y decimales con coma. También puedes escribir solo números.</p>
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
            <option value="EUR">EUR</option>
          </select>
        </div>

        <div className="field">
          <label htmlFor="movement-period">Quincena</label>
          <select
            id="movement-period"
            value={form.periodId}
            onChange={(event) => update("periodId", event.target.value)}
          >
            <option value="">Sin quincena</option>
            {periods.map((period) => (
              <option key={period.id} value={period.id}>
                {formatPeriodRange(period.startDate, period.endDate)}
              </option>
            ))}
          </select>
          <p className="field-hint">Cámbiala para trasladar el movimiento.</p>
        </div>

        {form.currency !== "COP" && (
          <div className="field field-full">
            <label htmlFor="movement-rate">Tasa COP por {form.currency}</label>
            <input
              id="movement-rate"
              type="text"
              inputMode="decimal"
              required
              placeholder="Ej. 4.000,55"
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
        {form.currency !== "COP" && (
          <span className="rate-note">El equivalente en COP se calcula con 2 decimales.</span>
        )}
      </div>

      {error && <p className="form-error" role="alert">{error}</p>}
    </form>
  );
}
