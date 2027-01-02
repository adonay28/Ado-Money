package ado.adomoney.fixedexpense;

import ado.adomoney.movement.MovementResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/fixed-expenses")
public class FixedExpenseController {

    private final FixedExpenseService service;

    public FixedExpenseController(FixedExpenseService service) {
        this.service = service;
    }

    @GetMapping
    public List<FixedExpenseResponse> list() {
        return service.list();
    }

    @PostMapping
    public ResponseEntity<FixedExpenseResponse> create(
            @Valid @RequestBody CreateFixedExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @PutMapping("/order")
    public List<FixedExpenseResponse> reorder(@Valid @RequestBody ReorderFixedExpensesRequest request) {
        return service.reorder(request);
    }

    @PutMapping("/{id}")
    public FixedExpenseResponse update(
            @PathVariable String id,
            @Valid @RequestBody CreateFixedExpenseRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/apply")
    public ResponseEntity<MovementResponse> apply(
            @PathVariable String id,
            @Valid @RequestBody ApplyFixedExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.apply(id, request));
    }
}
