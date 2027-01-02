import { useState } from "react";
import type { CategoryResponse, FixedExpenseResponse, MovementResponse } from "../api";
import { fixedExpenseIcon } from "../fixedExpenses/fixedExpenseIcons";
import CategoryLabel from "../categories/CategoryLabel";
import { formatCop, formatOriginal, formatRate } from "../format";
import { formatDate } from "../periods/periodFormat";
import ActionMenu from "../ui/ActionMenu";
import {
  ChevronLeftIcon,
  ChevronRightIcon,
  ExpenseIcon,
  IncomeIcon,
  MoveIcon,
  PencilIcon,
  RepeatIcon,
  TrashIcon,
  WalletIcon,
} from "../ui/icons";
import { EmptyState } from "../ui/StateMessage";

type Filter = "ALL" | "INCOME" | "EXPENSE" | "FIXED";

const filters: { value: Filter; label: string }[] = [
  { value: "ALL", label: "Todos los tipos" },
  { value: "INCOME", label: "Ingresos" },
  { value: "EXPENSE", label: "Gastos" },
  { value: "FIXED", label: "Gastos fijos" },
];

const PAGE_SIZE = 8;

function matches(movement: MovementResponse, filter: Filter): boolean {
  if (filter === "ALL") return true;
  if (filter === "FIXED") return movement.fixedExpenseId !== null;
  return movement.type === filter;
}

interface MovementListProps {
  subtitle: string;
  movements: MovementResponse[];
  categories: CategoryResponse[] | null;
  fixedExpenses: FixedExpenseResponse[] | null;
  /** Movimiento recién creado: la lista salta a su página y lo resalta. */
  recentId: string | null;
  onEdit: (movement: MovementResponse) => void;
  onMove?: (movement: MovementResponse) => void;
  onDelete: (movement: MovementResponse) => void;
}

export default function MovementList({
  subtitle,
  movements,
  categories,
  fixedExpenses,
  recentId,
  onEdit,
  onMove,
  onDelete,
}: MovementListProps) {
  const [filter, setFilter] = useState<Filter>("ALL");
  const [requestedPage, setPage] = useState(0);
  const [shownRecentId, setShownRecentId] = useState<string | null>(null);

  const recentIndex = movements.findIndex((movement) => movement.id === recentId);
  if (recentIndex >= 0 && recentId !== shownRecentId) {
    setShownRecentId(recentId);
    setFilter("ALL");
    setPage(Math.floor(recentIndex / PAGE_SIZE));
  }

  const filtered = movements.filter((movement) => matches(movement, filter));
  const pageCount = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const page = Math.min(requestedPage, pageCount - 1);
  const visible = filtered.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);

  return (
    <section className="panel movements" aria-labelledby="movements-title">
      <header className="panel-header">
        <div>
          <h2 id="movements-title">Movimientos de la quincena</h2>
          <p>{subtitle}</p>
        </div>
        {movements.length > 0 && (
          <select
            className="filter"
            aria-label="Filtrar movimientos por tipo"
            value={filter}
            onChange={(event) => {
              setFilter(event.target.value as Filter);
              setPage(0);
            }}
          >
            {filters.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        )}
      </header>

      {movements.length === 0 ? (
        <EmptyState icon={<WalletIcon />} title="Esta quincena está vacía">
          Agrega un ingreso o un gasto con los botones de abajo, o trae un gasto fijo desde su panel.
        </EmptyState>
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={<WalletIcon />}
          title="Sin resultados"
          action={
            <button className="button secondary" type="button" onClick={() => setFilter("ALL")}>
              Ver todos los tipos
            </button>
          }
        >
          No hay movimientos de este tipo en la quincena.
        </EmptyState>
      ) : (
        <>
          <table className="data-table movements-table">
            <thead>
              <tr>
                <th scope="col">Concepto</th>
                <th scope="col">Tipo</th>
                <th scope="col">Categoría</th>
                <th scope="col">Fecha</th>
                <th scope="col" className="numeric">Monto en COP</th>
                <th scope="col" className="numeric">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((movement) => (
                <MovementRow
                  key={movement.id}
                  fixedExpenses={fixedExpenses}
                  movement={movement}
                  categories={categories}
                  recent={movement.id === recentId}
                  onEdit={onEdit}
                  onMove={onMove}
                  onDelete={onDelete}
                />
              ))}
            </tbody>
          </table>

          <footer className="table-footer">
            <p role="status">
              {pageCount > 1
                ? `Mostrando ${page * PAGE_SIZE + 1}–${page * PAGE_SIZE + visible.length} de ${filtered.length} movimientos`
                : `Mostrando ${filtered.length} ${filtered.length === 1 ? "movimiento" : "movimientos"}`}
            </p>
            {pageCount > 1 && (
              <nav className="pagination" aria-label="Páginas de movimientos">
                <button
                  className="icon-button ghost"
                  type="button"
                  aria-label="Página anterior"
                  disabled={page === 0}
                  onClick={() => setPage(page - 1)}
                >
                  <ChevronLeftIcon />
                </button>
                {Array.from({ length: pageCount }, (_, index) => (
                  <button
                    key={index}
                    className="page-button"
                    type="button"
                    aria-label={`Página ${index + 1}`}
                    aria-current={index === page ? "page" : undefined}
                    onClick={() => setPage(index)}
                  >
                    {index + 1}
                  </button>
                ))}
                <button
                  className="icon-button ghost"
                  type="button"
                  aria-label="Página siguiente"
                  disabled={page === pageCount - 1}
                  onClick={() => setPage(page + 1)}
                >
                  <ChevronRightIcon />
                </button>
              </nav>
            )}
          </footer>
        </>
      )}
    </section>
  );
}

interface MovementRowProps
  extends Pick<MovementListProps, "categories" | "fixedExpenses" | "onEdit" | "onMove" | "onDelete"> {
  movement: MovementResponse;
  recent: boolean;
}

function MovementRow({
  movement,
  categories,
  fixedExpenses,
  recent,
  onEdit,
  onMove,
  onDelete,
}: MovementRowProps) {
  const income = movement.type === "INCOME";
  const fixed = movement.fixedExpenseId !== null;
  const tone = income ? "income" : fixed ? "fixed" : "expense";
  const template = fixed
    ? fixedExpenses?.find((item) => item.id === movement.fixedExpenseId)
    : undefined;
  // En COP el original solo aporta si se registró con más de 2 decimales.
  const showOriginal =
    movement.currency !== "COP" || movement.originalAmount !== movement.amountCop;

  return (
    <tr className={recent ? "recent" : undefined}>
      <td className="cell-main">
        <div className="concept">
          <span className={`concept-icon ${tone}`}>
            {income ? (
              <IncomeIcon />
            ) : fixed ? (
              template ? fixedExpenseIcon(template.icon).icon : <RepeatIcon />
            ) : (
              <ExpenseIcon />
            )}
          </span>
          <span className="concept-name" title={movement.description}>
            {movement.description}
          </span>
        </div>
      </td>
      <td className="cell-type">
        <span className={`badge ${tone}`}>
          {income ? "Ingreso" : fixed ? "Gasto fijo" : "Gasto"}
        </span>
      </td>
      <td className="cell-category">
        <CategoryLabel categoryId={movement.categoryId} categories={categories} />
      </td>
      <td className="cell-date">{movement.date ? formatDate(movement.date) : "Sin fecha"}</td>
      <td className="cell-amount numeric">
        <strong className={income ? "amount income" : "amount expense"}>
          {formatCop(income ? movement.amountCop : -movement.amountCop)}
        </strong>
        {showOriginal && (
          <small>
            <span>{formatOriginal(movement.originalAmount, movement.currency)}</span>
            {movement.exchangeRateCop !== null && (
              <>
                <span className="separator"> · </span>
                <span>{formatRate(movement.exchangeRateCop, movement.currency)}</span>
              </>
            )}
          </small>
        )}
      </td>
      <td className="cell-actions">
        <div className="row-actions">
          <button
            className="icon-button ghost"
            type="button"
            aria-label={`Editar ${movement.description}`}
            title="Editar"
            onClick={() => onEdit(movement)}
          >
            <PencilIcon />
          </button>
          <ActionMenu
            label={`Más acciones para ${movement.description}`}
            items={[
              ...(onMove
                ? [
                    {
                      label: "Trasladar a otra quincena",
                      icon: <MoveIcon />,
                      onSelect: () => onMove(movement),
                    },
                  ]
                : []),
              {
                label: "Eliminar",
                icon: <TrashIcon />,
                danger: true,
                onSelect: () => onDelete(movement),
              },
            ]}
          />
        </div>
      </td>
    </tr>
  );
}
