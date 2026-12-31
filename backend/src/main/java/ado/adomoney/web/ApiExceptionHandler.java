package ado.adomoney.web;

import ado.adomoney.category.CategoryAlreadyExistsException;
import ado.adomoney.category.CategoryNotFoundException;
import ado.adomoney.debt.DebtNotFoundException;
import ado.adomoney.fixedexpense.FixedExpenseAlreadyAppliedException;
import ado.adomoney.fixedexpense.FixedExpenseNotFoundException;
import ado.adomoney.movement.MovementNotFoundException;
import ado.adomoney.plan.PeriodNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .toList();

        return ResponseEntity.badRequest().body(new ApiError("Validación incorrecta", details));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> handleIllegalArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(MovementNotFoundException.class)
    public ResponseEntity<ApiError> handleMovementNotFound(MovementNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(PeriodNotFoundException.class)
    public ResponseEntity<ApiError> handlePeriodNotFound(PeriodNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(FixedExpenseNotFoundException.class)
    public ResponseEntity<ApiError> handleFixedExpenseNotFound(FixedExpenseNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(DebtNotFoundException.class)
    public ResponseEntity<ApiError> handleDebtNotFound(DebtNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(FixedExpenseAlreadyAppliedException.class)
    public ResponseEntity<ApiError> handleFixedExpenseAlreadyApplied(FixedExpenseAlreadyAppliedException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(CategoryNotFoundException.class)
    public ResponseEntity<ApiError> handleCategoryNotFound(CategoryNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(CategoryAlreadyExistsException.class)
    public ResponseEntity<ApiError> handleCategoryAlreadyExists(CategoryAlreadyExistsException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(exception.getMessage(), List.of()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest()
                .body(new ApiError("Cuerpo de petición inválido", List.of(exception.getMostSpecificCause().getMessage())));
    }
}
