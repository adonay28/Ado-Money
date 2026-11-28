import type { MovementResponse } from "../api";
import { formatCop, formatDecimal, truncate } from "../format";

interface MovementListProps {
  movements: MovementResponse[];
  onEdit: (movement: MovementResponse) => void;
  onDelete: (movement: MovementResponse) => void;
}

export default function MovementList({ movements, onEdit, onDelete }: MovementListProps) {
  if (movements.length === 0) {
    return <p className="empty">Todavía no hay movimientos registrados.</p>;
  }

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Fecha</th>
            <th>Descripción</th>
            <th>Tipo</th>
            <th>Importe original</th>
            <th>Tasa</th>
            <th>Equivalente COP</th>
            <th>Acciones</th>
          </tr>
        </thead>
        <tbody>
          {movements.map((movement) => (
            <tr key={movement.id}>
              <td>{movement.date ?? "—"}</td>
              <td>
                <span title={movement.description}>{truncate(movement.description, 30)}</span>
              </td>
              <td>
                <span className={`badge ${movement.type.toLowerCase()}`}>
                  {movement.type === "INCOME" ? "Ingreso" : "Gasto"}
                </span>
              </td>
              <td>{formatDecimal(movement.originalAmount)} {movement.currency}</td>
              <td>
                {movement.exchangeRateCop === null
                  ? "—"
                  : `${formatDecimal(movement.exchangeRateCop)} COP/${movement.currency}`}
              </td>
              <td className="amount-cop">{formatCop(movement.amountCop)}</td>
              <td>
                <div className="row-actions">
                  <button
                    className="link-button row-action-button"
                    type="button"
                    aria-label={`Editar movimiento ${movement.description}`}
                    title="Editar"
                    onClick={() => onEdit(movement)}
                  >
                    <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M12 20h9" />
                      <path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L8 18l-4 1 1-4Z" />
                    </svg>
                  </button>
                  <button
                    className="link-button danger row-action-button"
                    type="button"
                    aria-label={`Eliminar movimiento ${movement.description}`}
                    title="Eliminar"
                    onClick={() => onDelete(movement)}
                  >
                    <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M3 6h18" />
                      <path d="M8 6V4h8v2" />
                      <path d="m19 6-1 14H6L5 6" />
                      <path d="M10 11v5M14 11v5" />
                    </svg>
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
