package ado.adomoney.health;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    public record HealthResponse(String application, String status) {
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("Ado-Money", "ok");
    }
}
