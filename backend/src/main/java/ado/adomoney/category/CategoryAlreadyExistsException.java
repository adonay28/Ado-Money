package ado.adomoney.category;

public class CategoryAlreadyExistsException extends RuntimeException {

    public CategoryAlreadyExistsException(String name) {
        super("Ya existe la categoría «" + name + "»");
    }
}
