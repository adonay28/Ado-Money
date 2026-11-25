import type { MovementResponse } from "../api";

interface MovementListProps {
  movements: MovementResponse[];
  onEdit: (movement: MovementResponse) => void;
  onDelete: (movement: MovementResponse) => void;
}

const copFormatter = new Intl.NumberFormat("es-CO", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function formatCop(value: number): string {
  return copFormatter.format(value);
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
              <td>{movement.date}</td>
              <td>{movement.description}</td>
              <td>
                <span className={`badge ${movement.type.toLowerCase()}`}>
                  {movement.type === "INCOME" ? "Ingreso" : "Gasto"}
                </span>
              </td>
              <td>{movement.originalAmount} {movement.currency}</td>
              <td>
                {movement.exchangeRateCopPerUsd === null
                  ? "—"
                  : `${movement.exchangeRateCopPerUsd} COP/USD`}
              </td>
              <td className="amount-cop">{formatCop(movement.amountCop)}</td>
              <td>
                <div className="row-actions">
                  <button className="link-button" type="button" onClick={() => onEdit(movement)}>
                    Editar
                  </button>
                  <button className="link-button danger" type="button" onClick={() => onDelete(movement)}>
                    Eliminar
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
