import { useState, type FormEvent } from "react";
import {
  createCategory,
  updateCategory,
  type CategoryIconName,
  type CategoryResponse,
} from "../api";
import { TagIcon } from "../ui/icons";
import Modal, { ModalActions } from "../ui/Modal";
import { categoryIcons } from "./categoryIcons";

interface CategoryDialogProps {
  category?: CategoryResponse;
  onClose: () => void;
  onSaved: (message: string) => void;
}

const iconNames = Object.keys(categoryIcons) as CategoryIconName[];

export default function CategoryDialog({ category, onClose, onSaved }: CategoryDialogProps) {
  const [name, setName] = useState(category?.name ?? "");
  const [icon, setIcon] = useState<CategoryIconName>(category?.icon ?? "TAG");
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    const payload = { name: name.trim(), icon };
    const save = category ? updateCategory(category.id, payload) : createCategory(payload);

    save
      .then(() => {
        onSaved(category ? "Categoría actualizada correctamente" : "Categoría guardada correctamente");
        onClose();
      })
      .catch((cause: unknown) => {
        setError(cause instanceof Error ? cause.message : "No se pudo guardar la categoría");
      })
      .finally(() => setSubmitting(false));
  }

  return (
    <Modal
      title={category ? "Editar categoría" : "Agregar categoría"}
      description={category ? "El cambio se verá en todos sus registros." : undefined}
      icon={category ? categoryIcons[icon].icon : <TagIcon />}
      size="small"
      busy={submitting}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit}>
        <div className="form-grid">
          <div className="field field-full">
            <label htmlFor="category-name">Nombre</label>
            <input
              id="category-name"
              type="text"
              required
              maxLength={40}
              data-autofocus
              placeholder="Ej. Salud, mascotas"
              value={name}
              onChange={(event) => setName(event.target.value)}
            />
          </div>

          <fieldset className="field field-full">
            <legend>Icono</legend>
            <div className="icon-options">
              {iconNames.map((option) => (
                <label key={option} title={categoryIcons[option].label}>
                  <input
                    type="radio"
                    name="category-icon"
                    value={option}
                    aria-label={categoryIcons[option].label}
                    checked={option === icon}
                    onChange={() => setIcon(option)}
                  />
                  <span>{categoryIcons[option].icon}</span>
                </label>
              ))}
            </div>
          </fieldset>
        </div>

        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel={category ? "Guardar cambios" : "Guardar categoría"}
          busyLabel="Guardando…"
          busy={submitting}
          onCancel={onClose}
        />
      </form>
    </Modal>
  );
}
