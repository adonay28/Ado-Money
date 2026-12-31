import type { CategoryResponse } from "../api";
import { categoryIcons } from "./categoryIcons";

interface CategoryLabelProps {
  categoryId: number | null;
  /** `null` mientras la lista no se ha podido cargar. */
  categories: CategoryResponse[] | null;
}

export default function CategoryLabel({ categoryId, categories }: CategoryLabelProps) {
  if (categoryId === null) return <span className="category none">Sin categoría</span>;

  const category = categories?.find((item) => item.id === categoryId);
  if (!category) {
    return <span className="category none">{categories ? "Categoría no disponible" : "…"}</span>;
  }

  return (
    <span className="category">
      {categoryIcons[category.icon].icon}
      <span className="category-name" title={category.name}>
        {category.name}
      </span>
    </span>
  );
}
