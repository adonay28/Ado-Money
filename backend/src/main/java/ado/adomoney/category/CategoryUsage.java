package ado.adomoney.category;

/** Cuántos registros usan una categoría. */
public interface CategoryUsage {

    String getCategoryId();

    long getUsages();
}
