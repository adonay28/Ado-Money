import { useEffect } from "react";
import type { MovementResponse, MovementType, PeriodResponse } from "../api";
import MovementForm from "./MovementForm";

interface MovementDialogProps {
  type: MovementType;
  movement?: MovementResponse;
  periods: PeriodResponse[];
  periodId?: number;
  onClose: () => void;
  onCreated: (movement: MovementResponse) => void;
}

export default function MovementDialog({ type, movement, periods, periodId, onClose, onCreated }: MovementDialogProps) {
  useEffect(() => {
    function handleKey(event: KeyboardEvent): void {
      if (event.key === "Escape") onClose();
    }

    window.addEventListener("keydown", handleKey);
    return () => window.removeEventListener("keydown", handleKey);
  }, [onClose]);

  return (
    <div
      className="modal-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <div className="modal" role="dialog" aria-modal="true" aria-labelledby="movement-dialog-title">
        <div className="modal-header">
          <div>
            <p className="label">{movement ? "Editar movimiento" : "Nuevo movimiento"}</p>
            <h2 id="movement-dialog-title">
              {movement
                ? type === "INCOME"
                  ? "Editar ingreso"
                  : "Editar gasto"
                : type === "INCOME"
                  ? "Agregar ingreso"
                  : "Agregar gasto"}
            </h2>
          </div>
          <button className="icon-button" type="button" aria-label="Cerrar" onClick={onClose}>
            ×
          </button>
        </div>
        <MovementForm
          initialType={type}
          initialMovement={movement}
          periods={periods}
          periodId={periodId}
          onCancel={onClose}
          onCreated={(movement) => {
            onCreated(movement);
            onClose();
          }}
        />
      </div>
    </div>
  );
}
