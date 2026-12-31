import { useState, type FormEvent } from "react";
import { createDebt, updateDebt, type CreateDebtRequest, type DebtResponse } from "../api";
import { parseAmountInput, toAmountInput } from "../format";
import { CardIcon } from "../ui/icons";
import Modal, { ModalActions } from "../ui/Modal";
import MoneyFields, { type MoneyValue } from "../ui/MoneyFields";

interface DebtDialogProps {
  debt?: DebtResponse;
  onClose: () => void;
  onSaved: (message: string) => void;
}

export default function DebtDialog({ debt, onClose, onSaved }: DebtDialogProps) {
  const [description, setDescription] = useState(debt?.description ?? "");
  const [money, setMoney] = useState<MoneyValue>({
    amount: toAmountInput(debt?.originalAmount),
    currency: debt?.currency ?? "COP",
    rate: toAmountInput(debt?.exchangeRateCop),
  });
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    const payload: CreateDebtRequest = {
      description: description.trim(),
      originalAmount: parseAmountInput(money.amount),
      currency: money.currency,
      ...(money.currency !== "COP" ? { exchangeRateCop: parseAmountInput(money.rate) } : {}),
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
    <Modal
      title={debt ? "Editar deuda" : "Agregar deuda"}
      icon={<CardIcon />}
      tone="expense"
      busy={submitting}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit}>
        <div className="form-grid">
          <div className="field field-full">
            <label htmlFor="debt-description">Descripción</label>
            <input
              id="debt-description"
              type="text"
              required
              maxLength={255}
              data-autofocus
              placeholder="Ej. Tarjeta de crédito, préstamo con un amigo"
              value={description}
              onChange={(event) => setDescription(event.target.value)}
            />
          </div>
          <MoneyFields value={money} onChange={setMoney} />
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel={debt ? "Guardar cambios" : "Guardar deuda"}
          busyLabel="Guardando…"
          busy={submitting}
          tone="expense"
          onCancel={onClose}
        />
      </form>
    </Modal>
  );
}
