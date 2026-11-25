import { useState, type FormEvent } from "react";
import { createPeriod, type PeriodResponse } from "../api";
import { formatPeriodRange } from "./periodFormat";

interface PeriodTabsProps {
  periods: PeriodResponse[];
  selectedId: number | null;
  onSelect: (periodId: number) => void;
  onCreated: (period: PeriodResponse) => void;
  onNotify: (message: string) => void;
}

export default function PeriodTabs({ periods, selectedId, onSelect, onCreated, onNotify }: PeriodTabsProps) {
  const [creating, setCreating] = useState(false);
  const [startDate, setStartDate] = useState("2026-11-27");
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSaving(true);

    createPeriod({ startDate })
      .then((period) => {
        onCreated(period);
        onNotify("Quincena creada correctamente");
        setCreating(false);
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo crear la quincena");
      })
      .finally(() => setSaving(false));
  }

  return (
    <div className="period-tabs">
      <div className="period-strip" role="tablist" aria-label="Planificaciones">
        {periods.map((period) => (
          <button
            key={period.id}
            type="button"
            role="tab"
            aria-selected={period.id === selectedId}
            className={`period-chip ${period.id === selectedId ? "selected" : ""}`}
            onClick={() => onSelect(period.id)}
          >
            {formatPeriodRange(period.startDate, period.endDate)}
          </button>
        ))}
        <button
          type="button"
          className={`period-chip add ${creating ? "selected" : ""}`}
          onClick={() => setCreating((current) => !current)}
        >
          {creating ? "Cancelar" : "+ Nueva quincena"}
        </button>
      </div>

      {creating && (
        <form className="period-create" onSubmit={handleSubmit}>
          <label htmlFor="period-start">Fecha de inicio</label>
          <input
            id="period-start"
            type="date"
            required
            value={startDate}
            onChange={(event) => setStartDate(event.target.value)}
          />
          <button className="button" type="submit" disabled={saving}>
            {saving ? "Creando…" : "Crear quincena de 14 días"}
          </button>
          <span className="period-hint">La fecha final se calcula automáticamente.</span>
        </form>
      )}

      {error && <p className="form-error" role="alert">{error}</p>}
    </div>
  );
}
