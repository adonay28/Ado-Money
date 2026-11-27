package ado.adomoney.fixedexpense;

public class FixedExpenseAlreadyAppliedException extends RuntimeException {

    public FixedExpenseAlreadyAppliedException(String description) {
        super("El gasto fijo \"" + description + "\" ya está asignado a esta quincena");
    }
}
