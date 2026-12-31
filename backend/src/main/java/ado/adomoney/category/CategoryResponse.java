package ado.adomoney.category;

public record CategoryResponse(
        Long id,
        String name,
        CategoryIcon icon,
        long movementCount,
        long fixedExpenseCount) {
}
