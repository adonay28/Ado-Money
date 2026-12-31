package ado.adomoney.category;

public record CategoryResponse(
        String id,
        String name,
        CategoryIcon icon,
        long movementCount,
        long fixedExpenseCount) {
}
