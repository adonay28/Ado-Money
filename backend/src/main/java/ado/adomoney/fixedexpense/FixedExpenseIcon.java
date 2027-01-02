package ado.adomoney.fixedexpense;

/**
 * Iconos que el usuario puede elegir en un gasto fijo. Son independientes de la categoría.
 * El frontend dibuja uno por cada valor.
 */
public enum FixedExpenseIcon {
    REPEAT,
    HOME,
    SERVICES,
    INTERNET,
    PHONE,
    WORK,
    FOOD,
    TRANSPORT,
    ENTERTAINMENT,
    HEALTH,
    EDUCATION,
    SHOPPING,
    TRAVEL,
    GIFT,
    PET,
    SAVINGS,
    TAG,
    OTHER;

    public static final FixedExpenseIcon DEFAULT = REPEAT;
}
