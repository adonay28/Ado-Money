import { useState, type FormEvent } from "react";
import type { FixedExpenseResponse } from "../api";
import { toAmountInput } from "../format";
import { formatDueDay } from "./dueDay";
import { fixedExpenseIcon } from "./fixedExpenseIcons";
import Modal, { ModalActions } from "../ui/Modal";
import { MoneyPreview, RateField } from "../ui/MoneyFields";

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

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    onSubmit(rate);
  }

  return (
    <Modal
      title={`Asignar «${fixedExpense.description}»`}
      description={
        formatDueDay(fixedExpense.dueDay)
          ? `Está en ${fixedExpense.currency}: indica la tasa de esta quincena. ${formatDueDay(fixedExpense.dueDay)}.`
          : `Está en ${fixedExpense.currency}: indica la tasa de esta quincena.`
      }
      icon={fixedExpenseIcon(fixedExpense.icon).icon}
      tone="expense"
      size="small"
      busy={submitting}
      onClose={onCancel}
    >
      <form onSubmit={handleSubmit}>
        <div className="form-grid">
          <RateField
            currency={fixedExpense.currency}
            rate={rate}
            hint="Se captura al asignar el gasto; no se consulta una tasa externa."
            autoFocus
            onChange={setRate}
          />
          <MoneyPreview
            value={{
              amount: toAmountInput(fixedExpense.originalAmount),
              currency: fixedExpense.currency,
              rate,
            }}
          />
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel="Asignar a la quincena"
          busyLabel="Asignando…"
          busy={submitting}
          tone="expense"
          onCancel={onCancel}
        />
      </form>
    </Modal>
  );
}
