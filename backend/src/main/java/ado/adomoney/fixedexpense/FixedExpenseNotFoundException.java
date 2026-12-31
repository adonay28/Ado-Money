package ado.adomoney.fixedexpense;

public class FixedExpenseNotFoundException extends RuntimeException {

    public FixedExpenseNotFoundException(String id) {
        super("Gasto fijo no encontrado: " + id);
    }
}
