package ado.adomoney.category;

/** Cuántos registros usan una categoría. */
public interface CategoryUsage {

    Long getCategoryId();

    long getUsages();
}
