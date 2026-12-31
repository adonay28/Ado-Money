package ado.adomoney.movement;

public class MovementNotFoundException extends RuntimeException {

    public MovementNotFoundException(String id) {
        super("No existe el movimiento con id " + id);
    }
}
