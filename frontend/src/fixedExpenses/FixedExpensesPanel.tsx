import { useEffect, useRef, useState, type DragEvent, type KeyboardEvent } from "react";
import {
  deleteFixedExpense,
  reorderFixedExpenses,
  type CategoryResponse,
  type FixedExpenseResponse,
} from "../api";
import CategoryLabel from "../categories/CategoryLabel";
import ConfirmDialog from "../ConfirmDialog";
import { formatOriginal } from "../format";
import ActionMenu from "../ui/ActionMenu";
import {
  ArrowDownIcon,
  ArrowUpIcon,
  CheckIcon,
  GripIcon,
  PencilIcon,
  PlusIcon,
  RepeatIcon,
  TrashIcon,
} from "../ui/icons";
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
const DRAG_TYPE = "application/x-fixed-expense-id";

function avatarTone(id: string): number {
  let sum = 0;
  for (const character of id) sum += character.charCodeAt(0);
  return sum % AVATAR_TONES;
}

function moveId(ids: string[], fromId: string, toIndex: number): string[] {
  const fromIndex = ids.indexOf(fromId);
  if (fromIndex < 0 || toIndex < 0 || toIndex >= ids.length || fromIndex === toIndex) return ids;
  const next = [...ids];
  next.splice(fromIndex, 1);
  next.splice(toIndex, 0, fromId);
  return next;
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
  const [reorderError, setReorderError] = useState("");
  const [reordering, setReordering] = useState(false);
  const [draggingId, setDraggingId] = useState<string | null>(null);
  const [dropTargetId, setDropTargetId] = useState<string | null>(null);
  const [announcement, setAnnouncement] = useState("");
  const focusId = useRef<string | null>(null);
  const { data, error, reload } = fixedExpenses;

  useEffect(() => {
    if (!focusId.current || !data) return;
    const handle = document.querySelector<HTMLElement>(`[data-reorder-id="${focusId.current}"]`);
    handle?.focus();
    focusId.current = null;
  }, [data]);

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

  async function persistOrder(ids: string[], movedId: string): Promise<void> {
    if (!data || reordering) return;
    const current = data.map((item) => item.id);
    if (ids.join() === current.join()) return;

    setReordering(true);
    setReorderError("");
    try {
      await reorderFixedExpenses(ids);
      focusId.current = movedId;
      await reload();
      const position = ids.indexOf(movedId) + 1;
      const moved = data.find((item) => item.id === movedId);
      setAnnouncement(
        `${moved?.description ?? "Gasto fijo"} quedó en la posición ${position} de ${ids.length}`,
      );
      onNotify("Orden de gastos fijos actualizado");
    } catch (cause: unknown) {
      setReorderError(cause instanceof Error ? cause.message : "No se pudo guardar el orden");
      await reload();
    } finally {
      setReordering(false);
      setDraggingId(null);
      setDropTargetId(null);
    }
  }

  function reorderTo(fromId: string, toIndex: number): void {
    if (!data) return;
    void persistOrder(
      moveId(
        data.map((item) => item.id),
        fromId,
        toIndex,
      ),
      fromId,
    );
  }

  function handleListDragOver(event: DragEvent<HTMLElement>, targetId: string): void {
    if (!event.dataTransfer.types.includes(DRAG_TYPE)) return;
    event.preventDefault();
    event.stopPropagation();
    event.dataTransfer.dropEffect = "move";
    setDropTargetId(targetId);
  }

  function handleListDrop(event: DragEvent<HTMLElement>, targetId: string): void {
    const fromId = event.dataTransfer.getData(DRAG_TYPE) || draggingId;
    if (!fromId || !data) return;
    event.preventDefault();
    event.stopPropagation();
    const targetIndex = data.findIndex((item) => item.id === targetId);
    reorderTo(fromId, targetIndex);
  }

  function handleGripKey(event: KeyboardEvent<HTMLElement>, id: string, index: number): void {
    if (event.key === "ArrowUp") {
      event.preventDefault();
      reorderTo(id, index - 1);
    } else if (event.key === "ArrowDown") {
      event.preventDefault();
      reorderTo(id, index + 1);
    }
  }

  return (
    <aside className="panel fixed-expenses" aria-labelledby="fixed-expenses-title">
      <header className="panel-header">
        <div>
          <h2 id="fixed-expenses-title">Gastos fijos</h2>
          <p>
            <span className="drag-hint">
              Arrastra el asa para ordenar, o la tarjeta hacia la quincena. También puedes usar las
              flechas del teclado en el asa.
            </span>
            <span className="tap-hint">Pulsa «Agregar» para sumarlos a la quincena. El menú cambia el orden.</span>
          </p>
        </div>
      </header>

      <p className="sr-only" aria-live="polite">
        {announcement}
      </p>

      {reorderError && (
        <p className="alert" role="alert">
          {reorderError}
        </p>
      )}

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
          {data.map((fixedExpense, index) => {
            const applied = appliedIds.has(fixedExpense.id);

            return (
              <li
                key={fixedExpense.id}
                className={`fixed-expense-card${applied ? " applied" : ""}${
                  draggingId === fixedExpense.id ? " dragging" : ""
                }${dropTargetId === fixedExpense.id && draggingId !== fixedExpense.id ? " drop-target" : ""}`}
                draggable={!reordering}
                onDragStart={(event) => {
                  event.dataTransfer.setData(DRAG_TYPE, fixedExpense.id);
                  event.dataTransfer.effectAllowed = "copyMove";
                  setDraggingId(fixedExpense.id);
                }}
                onDragEnd={() => {
                  setDraggingId(null);
                  setDropTargetId(null);
                }}
                onDragOver={(event) => handleListDragOver(event, fixedExpense.id)}
                onDrop={(event) => handleListDrop(event, fixedExpense.id)}
              >
                <span
                  className="grip"
                  role="button"
                  tabIndex={reordering || data.length < 2 ? -1 : 0}
                  data-reorder-id={fixedExpense.id}
                  aria-label={`Reordenar ${fixedExpense.description}. Usa las flechas arriba y abajo.`}
                  aria-disabled={reordering || data.length < 2}
                  onKeyDown={(event) => handleGripKey(event, fixedExpense.id, index)}
                >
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
                    ...(index > 0
                      ? [
                          {
                            label: "Subir",
                            icon: <ArrowUpIcon />,
                            onSelect: () => reorderTo(fixedExpense.id, index - 1),
                          },
                        ]
                      : []),
                    ...(index < data.length - 1
                      ? [
                          {
                            label: "Bajar",
                            icon: <ArrowDownIcon />,
                            onSelect: () => reorderTo(fixedExpense.id, index + 1),
                          },
                        ]
                      : []),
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
