package ado.adomoney.movement;

public class MovementNotFoundException extends RuntimeException {

    public MovementNotFoundException(Long id) {
        super("No existe el movimiento con id " + id);
    }
}
