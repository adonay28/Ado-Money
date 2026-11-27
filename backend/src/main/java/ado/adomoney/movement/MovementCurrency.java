package ado.adomoney.movement;

public enum MovementCurrency {
    COP,
    USD,
    EUR;

    public boolean requiresCopRate() {
        return this != COP;
    }
}
