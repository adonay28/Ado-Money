package ado.adomoney.debt;

public class DebtNotFoundException extends RuntimeException {

    public DebtNotFoundException(String id) {
        super("No se encontró la deuda con id " + id);
    }
}
