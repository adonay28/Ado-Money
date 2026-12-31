import { useEffect, useState } from "react";
import { deleteCategory, type CategoryResponse } from "../api";
import ConfirmDialog from "../ConfirmDialog";
import { PencilIcon, PlusIcon, TagIcon, TrashIcon } from "../ui/icons";
import { EmptyState, ErrorState, Skeleton } from "../ui/StateMessage";
import type { Resource } from "../useResource";
import CategoryDialog from "./CategoryDialog";
import { categoryIcons } from "./categoryIcons";

interface CategoriesViewProps {
  categories: Resource<CategoryResponse[]>;
  /** Tras eliminar una, sus movimientos y gastos fijos quedan sin categoría. */
  onDeleted: () => Promise<void>;
  onRetry: () => void;
  onNotify: (message: string) => void;
}

function plural(count: number, one: string, many: string): string {
  return `${count} ${count === 1 ? one : many}`;
}

function usageLabel({ movementCount, fixedExpenseCount }: CategoryResponse): string {
  const parts = [
    ...(movementCount ? [plural(movementCount, "movimiento", "movimientos")] : []),
    ...(fixedExpenseCount ? [plural(fixedExpenseCount, "gasto fijo", "gastos fijos")] : []),
  ];
  return parts.join(" y ");
}

function deleteMessage(category: CategoryResponse): string {
  const usage = usageLabel(category);
  if (!usage) return `¿Eliminar la categoría «${category.name}»? Ningún registro la usa.`;

  const single = category.movementCount + category.fixedExpenseCount === 1;
  return `¿Eliminar la categoría «${category.name}»? ${usage} ${
    single ? "quedará" : "quedarán"
  } «Sin categoría». No se borra ningún registro ni cambia su importe.`;
}

export default function CategoriesView({
  categories,
  onDeleted,
  onRetry,
  onNotify,
}: CategoriesViewProps) {
  const [dialog, setDialog] = useState<{ category?: CategoryResponse } | null>(null);
  const [pendingId, setPendingId] = useState<string | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const { data, error, reload } = categories;

  // Los registros pudieron cambiar en otra pantalla y con ellos cuántos usan cada categoría.
  useEffect(() => void reload(), [reload]);

  const pendingDelete = data?.find((category) => category.id === pendingId);

  async function confirmDelete(): Promise<void> {
    if (!pendingDelete) return;

    setDeleting(true);
    setDeleteError("");
    try {
      await deleteCategory(pendingDelete.id);
      await onDeleted();
      setPendingId(null);
      onNotify("Categoría eliminada correctamente");
    } catch (cause: unknown) {
      setDeleteError(cause instanceof Error ? cause.message : "No se pudo eliminar la categoría");
    } finally {
      setDeleting(false);
    }
  }

  if (!data) {
    return (
      <section className="panel">
        {error ? (
          <ErrorState title="No se pudieron cargar las categorías" message={error} onRetry={onRetry} />
        ) : (
          <Skeleton label="Cargando categorías…" rows={6} />
        )}
      </section>
    );
  }

  return (
    <div className="categories-view">
      {error && (
        <p className="alert" role="alert">
          <span>No se pudieron actualizar las categorías: {error}</span>
          <button className="button secondary compact" type="button" onClick={onRetry}>
            Reintentar
          </button>
        </p>
      )}

      <section className="panel" aria-labelledby="categories-title">
        <header className="panel-header">
          <div>
            <h2 id="categories-title">Categorías</h2>
            <p>Clasifica tus movimientos y gastos fijos. Puedes cambiarlas cuando quieras.</p>
          </div>
        </header>

        {data.length === 0 ? (
          <EmptyState icon={<TagIcon />} title="No tienes categorías">
            Agrega la primera con el botón de abajo.
          </EmptyState>
        ) : (
          <ul className="category-list">
            {data.map((category) => (
              <li key={category.id}>
                <span className="category-avatar">{categoryIcons[category.icon].icon}</span>
                <div className="category-info">
                  <strong>{category.name}</strong>
                  <span>{usageLabel(category) || "Sin registros"}</span>
                </div>
                <div className="row-actions">
                  <button
                    className="icon-button ghost"
                    type="button"
                    aria-label={`Editar categoría ${category.name}`}
                    title="Editar"
                    onClick={() => setDialog({ category })}
                  >
                    <PencilIcon />
                  </button>
                  <button
                    className="icon-button ghost danger"
                    type="button"
                    aria-label={`Eliminar categoría ${category.name}`}
                    title="Eliminar"
                    onClick={() => {
                      setDeleteError("");
                      setPendingId(category.id);
                      void reload();
                    }}
                  >
                    <TrashIcon />
                  </button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>

      <div className="primary-actions single">
        <button className="button income" type="button" onClick={() => setDialog({})}>
          <PlusIcon />
          Agregar categoría
        </button>
      </div>

      {dialog && (
        <CategoryDialog
          category={dialog.category}
          onClose={() => setDialog(null)}
          onSaved={(message) => {
            void reload();
            onNotify(message);
          }}
        />
      )}

      {pendingDelete && (
        <ConfirmDialog
          title="Eliminar categoría"
          message={deleteMessage(pendingDelete)}
          busy={deleting}
          error={deleteError}
          onCancel={() => setPendingId(null)}
          onConfirm={() => void confirmDelete()}
        />
      )}
    </div>
  );
}
