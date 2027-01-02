import { useState } from "react";
import { deleteFixedExpense, type CategoryResponse, type FixedExpenseResponse } from "../api";
import CategoryLabel from "../categories/CategoryLabel";
import ConfirmDialog from "../ConfirmDialog";
import { formatOriginal } from "../format";
import ActionMenu from "../ui/ActionMenu";
import { CheckIcon, GripIcon, PencilIcon, PlusIcon, RepeatIcon, TrashIcon } from "../ui/icons";
import { EmptyState, ErrorState, Skeleton } from "../ui/StateMessage";
import type { Resource } from "../useResource";
import FixedExpenseDialog from "./FixedExpenseDialog";
import { formatDueDay } from "./dueDay";
import { fixedExpenseIcon } from "./fixedExpenseIcons";

interface FixedExpensesPanelProps {
  fixedExpenses: Resource<FixedExpenseResponse[]>;
  categories: Resource<CategoryResponse[]>;
  appliedIds: Set<string>;
  canApply: boolean;
  onApply: (fixedExpense: FixedExpenseResponse) => void;
  onNotify: (message: string) => void;
}

const AVATAR_TONES = 5;

function avatarTone(id: string): number {
  let sum = 0;
  for (const character of id) sum += character.charCodeAt(0);
  return sum % AVATAR_TONES;
}

export default function FixedExpensesPanel({
  fixedExpenses,
  categories,
  appliedIds,
  canApply,
  onApply,
  onNotify,
}: FixedExpensesPanelProps) {
  const [dialog, setDialog] = useState<{ fixedExpense?: FixedExpenseResponse } | null>(null);
  const [pendingDelete, setPendingDelete] = useState<FixedExpenseResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const { data, error, reload } = fixedExpenses;

  async function confirmDelete(): Promise<void> {
    if (!pendingDelete) return;

    setDeleting(true);
    setDeleteError("");
    try {
      await deleteFixedExpense(pendingDelete.id);
      await reload();
      setPendingDelete(null);
      onNotify("Gasto fijo eliminado correctamente");
    } catch (cause: unknown) {
      setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar el gasto fijo");
    } finally {
      setDeleting(false);
    }
  }

  return (
    <aside className="panel fixed-expenses" aria-labelledby="fixed-expenses-title">
      <header className="panel-header">
        <div>
          <h2 id="fixed-expenses-title">Gastos fijos</h2>
          <p>
            <span className="drag-hint">Arrástralos a la quincena o pulsa «Agregar».</span>
            <span className="tap-hint">Pulsa «Agregar» para sumarlos a la quincena.</span>
          </p>
        </div>
      </header>

      {error ? (
        <ErrorState
          title="No se pudieron cargar"
          message={error}
          onRetry={() => void reload()}
        />
      ) : !data ? (
        <Skeleton label="Cargando gastos fijos…" rows={3} />
      ) : data.length === 0 ? (
        <EmptyState icon={<RepeatIcon />} title="Sin gastos fijos">
          Guarda aquí los gastos que repites para asignarlos a cada quincena.
        </EmptyState>
      ) : (
        <ul className="fixed-expenses-list">
          {data.map((fixedExpense) => {
            const applied = appliedIds.has(fixedExpense.id);

            return (
              <li
                key={fixedExpense.id}
                className={`fixed-expense-card${applied ? " applied" : ""}`}
                draggable={canApply && !applied}
                onDragStart={(event) => {
                  event.dataTransfer.setData("application/x-fixed-expense-id", fixedExpense.id);
                  event.dataTransfer.effectAllowed = "copy";
                }}
              >
                <span className="grip">
                  <GripIcon />
                </span>
                <span
                  className={`avatar avatar-${avatarTone(fixedExpense.id)}`}
                  title={fixedExpenseIcon(fixedExpense.icon).label}
                  aria-hidden="true"
                >
                  {fixedExpenseIcon(fixedExpense.icon).icon}
                </span>
                <div className="fixed-expense-info">
                  <strong title={fixedExpense.description}>{fixedExpense.description}</strong>
                  <span className="fixed-expense-amount">
                    {formatOriginal(fixedExpense.originalAmount, fixedExpense.currency)}
                  </span>
                  {formatDueDay(fixedExpense.dueDay) && (
                    <span
                      className="fixed-expense-due"
                      title={
                        fixedExpense.dueDay !== null
                          ? `Día guardado: ${fixedExpense.dueDay}`
                          : undefined
                      }
                    >
                      {formatDueDay(fixedExpense.dueDay)}
                    </span>
                  )}
                  {fixedExpense.categoryId !== null && (
                    <CategoryLabel
                      categoryId={fixedExpense.categoryId}
                      categories={categories.data}
                    />
                  )}
                </div>
                <ActionMenu
                  label={`Más acciones para ${fixedExpense.description}`}
                  items={[
                    {
                      label: "Editar",
                      icon: <PencilIcon />,
                      onSelect: () => setDialog({ fixedExpense }),
                    },
                    {
                      label: "Eliminar",
                      icon: <TrashIcon />,
                      danger: true,
                      onSelect: () => {
                        setDeleteError("");
                        setPendingDelete(fixedExpense);
                      },
                    },
                  ]}
                />
                {/* aria-disabled en lugar de disabled: así el foco no se pierde al asignar. */}
                <button
                  className="assign-button"
                  type="button"
                  aria-disabled={!canApply || applied}
                  aria-label={
                    applied
                      ? `${fixedExpense.description}: en esta quincena`
                      : `Agregar ${fixedExpense.description} a planificación actual`
                  }
                  title={applied ? "Ya está asignado a esta quincena" : "Agregar a planificación actual"}
                  onClick={() => {
                    if (canApply && !applied) onApply(fixedExpense);
                  }}
                >
                  {applied ? <CheckIcon /> : <PlusIcon />}
                  {applied ? "En esta quincena" : "Agregar"}
                </button>
              </li>
            );
          })}
        </ul>
      )}

      <button className="add-dashed" type="button" onClick={() => setDialog({})}>
        <PlusIcon />
        Agregar gasto fijo
      </button>

      {dialog && (
        <FixedExpenseDialog
          fixedExpense={dialog.fixedExpense}
          categories={categories}
          onClose={() => setDialog(null)}
          onSaved={(message) => {
            void reload();
            onNotify(message);
          }}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar gasto fijo"
          message={`¿Eliminar el gasto fijo «${pendingDelete.description}»? Los movimientos ya asignados no se eliminarán.`}
          busy={deleting}
          error={deleteError}
          onCancel={() => setPendingDelete(null)}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </aside>
  );
}
