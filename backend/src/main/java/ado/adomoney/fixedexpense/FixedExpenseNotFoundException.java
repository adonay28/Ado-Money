package ado.adomoney.fixedexpense;

public class FixedExpenseNotFoundException extends RuntimeException {

    public FixedExpenseNotFoundException(Long id) {
        super("Gasto fijo no encontrado: " + id);
    }
}
