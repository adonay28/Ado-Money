import { useState, type FormEvent } from "react";
import { createPeriod, type PeriodResponse } from "../api";
import { CalendarIcon } from "../ui/icons";
import Modal, { ModalActions } from "../ui/Modal";
import { dayAfter } from "./periodFormat";

const FIRST_PERIOD_START = "2026-11-27";

interface CreatePeriodDialogProps {
  periods: PeriodResponse[];
  onClose: () => void;
  onCreated: (period: PeriodResponse) => void;
}

export default function CreatePeriodDialog({ periods, onClose, onCreated }: CreatePeriodDialogProps) {
  const last = periods.at(-1);
  const [startDate, setStartDate] = useState(last ? dayAfter(last.endDate) : FIRST_PERIOD_START);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSaving(true);

    createPeriod({ startDate })
      .then((period) => {
        onCreated(period);
        onClose();
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo crear la quincena");
      })
      .finally(() => setSaving(false));
  }

  return (
    <Modal
      title="Nueva quincena"
      description="Dura 14 días; la fecha final se calcula automáticamente."
      icon={<CalendarIcon />}
      size="small"
      busy={saving}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit}>
        <div className="field">
          <label htmlFor="period-start">Fecha de inicio</label>
          <input
            id="period-start"
            type="date"
            required
            data-autofocus
            value={startDate}
            onChange={(event) => setStartDate(event.target.value)}
          />
          {last && (
            <p className="field-hint">Sugerida: el día siguiente a la última quincena creada.</p>
          )}
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel="Crear quincena"
          busyLabel="Creando…"
          busy={saving}
          onCancel={onClose}
        />
      </form>
    </Modal>
  );
}
