import { useState, type FormEvent } from "react";
import {
  createMovement,
  updateMovement,
  type CategoryResponse,
  type CreateMovementRequest,
  type MovementResponse,
  type MovementType,
  type PeriodResponse,
} from "../api";
import CategoryField from "../categories/CategoryField";
import { parseAmountInput, toAmountInput } from "../format";
import { formatPeriodRangeWithYear } from "../periods/periodFormat";
import { ExpenseIcon, IncomeIcon } from "../ui/icons";
import Modal, { ModalActions } from "../ui/Modal";
import MoneyFields, { type MoneyValue } from "../ui/MoneyFields";
import SegmentedControl from "../ui/SegmentedControl";
import type { Resource } from "../useResource";

interface MovementDialogProps {
  type: MovementType;
  movement?: MovementResponse;
  periods: PeriodResponse[];
  categories: Resource<CategoryResponse[]>;
  periodId?: number;
  /** Abre el popup con el foco en la quincena, para trasladar el movimiento. */
  focusPeriod?: boolean;
  onClose: () => void;
  onSaved: (movement: MovementResponse) => void;
}

const typeOptions: { value: MovementType; label: string }[] = [
  { value: "INCOME", label: "Ingreso" },
  { value: "EXPENSE", label: "Gasto" },
];

export default function MovementDialog({
  type: initialType,
  movement,
  periods,
  categories,
  periodId: visiblePeriodId,
  focusPeriod = false,
  onClose,
  onSaved,
}: MovementDialogProps) {
  const [type, setType] = useState(initialType);
  const [date, setDate] = useState(movement?.date ?? "");
  const [description, setDescription] = useState(movement?.description ?? "");
  const [categoryId, setCategoryId] = useState(String(movement?.categoryId ?? ""));
  const [periodId, setPeriodId] = useState(String(movement?.periodId ?? visiblePeriodId ?? ""));
  const [money, setMoney] = useState<MoneyValue>({
    amount: toAmountInput(movement?.originalAmount),
    currency: movement?.currency ?? "COP",
    rate: toAmountInput(movement?.exchangeRateCop),
  });
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const noun = type === "INCOME" ? "ingreso" : "gasto";
  const tone = type === "INCOME" ? "income" : "expense";

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    const payload: CreateMovementRequest = {
      type,
      ...(date ? { date } : {}),
      description: description.trim(),
      originalAmount: parseAmountInput(money.amount),
      currency: money.currency,
      ...(money.currency !== "COP" ? { exchangeRateCop: parseAmountInput(money.rate) } : {}),
      periodId: periodId ? Number(periodId) : undefined,
      categoryId: categoryId ? Number(categoryId) : undefined,
    };

    const save = movement ? updateMovement(movement.id, payload) : createMovement(payload);

    save
      .then((saved) => {
        onSaved(saved);
        onClose();
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo guardar el movimiento");
      })
      .finally(() => setSubmitting(false));
  }

  return (
    <Modal
      title={movement ? `Editar ${noun}` : `Agregar ${noun}`}
      icon={type === "INCOME" ? <IncomeIcon /> : <ExpenseIcon />}
      tone={tone}
      busy={submitting}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit}>
        <div className="form-grid">
          <div className="field-full">
            <SegmentedControl legend="Tipo" options={typeOptions} value={type} onChange={setType} />
          </div>

          <div className="field field-full">
            <label htmlFor="movement-description">Descripción</label>
            <input
              id="movement-description"
              type="text"
              required
              maxLength={255}
              data-autofocus={focusPeriod ? undefined : true}
              placeholder={type === "INCOME" ? "Ej. Sueldo, pago freelance" : "Ej. Mercado, transporte"}
              value={description}
              onChange={(event) => setDescription(event.target.value)}
            />
          </div>

          <CategoryField categories={categories} value={categoryId} onChange={setCategoryId} />

          <MoneyFields value={money} onChange={setMoney} />

          <div className="field">
            <label htmlFor="movement-date">Fecha (opcional)</label>
            <input
              id="movement-date"
              type="date"
              value={date}
              onChange={(event) => setDate(event.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="movement-period">Quincena</label>
            <select
              id="movement-period"
              data-autofocus={focusPeriod || undefined}
              aria-describedby={movement ? "movement-period-hint" : undefined}
              value={periodId}
              onChange={(event) => setPeriodId(event.target.value)}
            >
              <option value="">Sin quincena</option>
              {periods.map((period) => (
                <option key={period.id} value={period.id}>
                  {formatPeriodRangeWithYear(period)}
                </option>
              ))}
            </select>
            {movement && (
              <p className="field-hint" id="movement-period-hint">
                Cámbiala para trasladar el movimiento.
              </p>
            )}
          </div>
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel={movement ? "Guardar cambios" : `Guardar ${noun}`}
          busyLabel="Guardando…"
          busy={submitting}
          tone={tone}
          onCancel={onClose}
        />
      </form>
    </Modal>
  );
}
