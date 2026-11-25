package ado.adomoney.period;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/periods")
public class PeriodController {

    private final PeriodService service;

    public PeriodController(PeriodService service) {
        this.service = service;
    }

    @GetMapping
    public List<PeriodResponse> list() {
        return service.list();
    }

    @GetMapping("/initial")
    public ResponseEntity<PeriodResponse> initial() {
        PeriodResponse period = service.initial(LocalDate.now());
        return period == null
                ? ResponseEntity.noContent().build()
                : ResponseEntity.ok(period);
    }

    @PostMapping
    public ResponseEntity<PeriodResponse> create(@Valid @RequestBody CreatePeriodRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }
}
