package ado.adomoney.category;

public class CategoryNotFoundException extends RuntimeException {

    public CategoryNotFoundException(String id) {
        super("No existe la categoría con id " + id);
    }
}
