import { useId } from "react";
import type { CategoryResponse } from "../api";
import type { Resource } from "../useResource";

interface CategoryFieldProps {
  categories: Resource<CategoryResponse[]>;
  /** Id elegido, o cadena vacía si no tiene categoría. */
  value: string;
  onChange: (value: string) => void;
}

export default function CategoryField({ categories, value, onChange }: CategoryFieldProps) {
  const id = useId();
  const { data, error } = categories;

  return (
    <div className="field field-full">
      <label htmlFor={id}>Categoría (opcional)</label>
      <select
        id={id}
        disabled={!data}
        aria-describedby={data ? undefined : `${id}-hint`}
        value={data ? value : ""}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">{data ? "Sin categoría" : "No disponible"}</option>
        {data?.map((category) => (
          <option key={category.id} value={category.id}>
            {category.name}
          </option>
        ))}
      </select>
      {!data && (
        <p className="field-hint" id={`${id}-hint`}>
          {error
            ? "No se pudieron cargar las categorías. Puedes guardar sin cambiarla."
            : "Cargando categorías…"}
        </p>
      )}
    </div>
  );
}
