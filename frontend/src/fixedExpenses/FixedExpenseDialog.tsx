import { useState, type FormEvent } from "react";
import {
  createFixedExpense,
  updateFixedExpense,
  type CategoryResponse,
  type CreateFixedExpenseRequest,
  type FixedExpenseIconName,
  type FixedExpenseResponse,
} from "../api";
import CategoryField from "../categories/CategoryField";
import { parseAmountInput, toAmountInput } from "../format";
import { parseDueDayInput } from "./dueDay";
import { defaultFixedExpenseIcon, fixedExpenseIcon, fixedExpenseIcons } from "./fixedExpenseIcons";
import Modal, { ModalActions } from "../ui/Modal";
import MoneyFields, { type MoneyValue } from "../ui/MoneyFields";
import type { Resource } from "../useResource";

const iconNames = Object.keys(fixedExpenseIcons) as FixedExpenseIconName[];

interface FixedExpenseDialogProps {
  fixedExpense?: FixedExpenseResponse;
  categories: Resource<CategoryResponse[]>;
  onClose: () => void;
  onSaved: (message: string) => void;
}

export default function FixedExpenseDialog({
  fixedExpense,
  categories,
  onClose,
  onSaved,
}: FixedExpenseDialogProps) {
  const [description, setDescription] = useState(fixedExpense?.description ?? "");
  const [categoryId, setCategoryId] = useState(String(fixedExpense?.categoryId ?? ""));
  const [dueDay, setDueDay] = useState(
    fixedExpense?.dueDay === null || fixedExpense?.dueDay === undefined ? "" : String(fixedExpense.dueDay),
  );
  const [icon, setIcon] = useState<FixedExpenseIconName>(fixedExpense?.icon ?? defaultFixedExpenseIcon);
  const [money, setMoney] = useState<MoneyValue>({
    amount: toAmountInput(fixedExpense?.originalAmount),
    currency: fixedExpense?.currency ?? "COP",
    rate: "",
  });
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");

    const parsedDueDay = parseDueDayInput(dueDay);
    if (typeof parsedDueDay === "string") {
      setError(parsedDueDay);
      return;
    }

    setSubmitting(true);

    const payload: CreateFixedExpenseRequest = {
      description: description.trim(),
      originalAmount: parseAmountInput(money.amount),
      currency: money.currency,
      categoryId: categories.data ? categoryId || undefined : fixedExpense?.categoryId ?? undefined,
      dueDay: parsedDueDay,
      icon,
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
    <Modal
      title={fixedExpense ? "Editar gasto fijo" : "Agregar gasto fijo"}
      description="Guárdalo una vez y asígnalo a cada quincena cuando corresponda."
      icon={fixedExpenseIcon(icon).icon}
      tone="expense"
      busy={submitting}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit}>
        <div className="form-grid">
          <div className="field field-full">
            <label htmlFor="fixed-expense-description">Descripción</label>
            <input
              id="fixed-expense-description"
              type="text"
              required
              maxLength={255}
              data-autofocus
              placeholder="Ej. Arriendo, internet, gimnasio"
              value={description}
              onChange={(event) => setDescription(event.target.value)}
            />
          </div>
          <CategoryField categories={categories} value={categoryId} onChange={setCategoryId} />
          <fieldset className="field field-full">
            <legend>Icono</legend>
            <div className="icon-options">
              {iconNames.map((option) => (
                <label key={option} title={fixedExpenseIcons[option].label}>
                  <input
                    type="radio"
                    name="fixed-expense-icon"
                    value={option}
                    aria-label={fixedExpenseIcons[option].label}
                    checked={option === icon}
                    onChange={() => setIcon(option)}
                  />
                  <span>{fixedExpenseIcons[option].icon}</span>
                </label>
              ))}
            </div>
          </fieldset>
          <div className="field field-full">
            <label htmlFor="fixed-expense-due-day">Día de vencimiento (opcional)</label>
            <input
              id="fixed-expense-due-day"
              type="text"
              inputMode="numeric"
              autoComplete="off"
              placeholder="1 a 31"
              value={dueDay}
              onChange={(event) => setDueDay(event.target.value)}
            />
            <p className="field-hint">
              Día fijo del mes. Si el mes no tiene ese día, se muestra el último día de ese mes.
            </p>
          </div>
          <MoneyFields value={money} onChange={setMoney} withRate={false} />
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel={fixedExpense ? "Guardar cambios" : "Guardar gasto fijo"}
          busyLabel="Guardando…"
          busy={submitting}
          tone="expense"
          onCancel={onClose}
        />
      </form>
    </Modal>
  );
}
