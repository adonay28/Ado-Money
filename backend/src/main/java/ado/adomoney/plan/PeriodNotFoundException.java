package ado.adomoney.plan;

public class PeriodNotFoundException extends RuntimeException {

    public PeriodNotFoundException(Long periodId) {
        super("No existe la quincena con id " + periodId);
    }
}
