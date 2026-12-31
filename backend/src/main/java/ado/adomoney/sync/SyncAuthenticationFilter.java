package ado.adomoney.sync;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.InetAddress;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SyncAuthenticationFilter extends OncePerRequestFilter {

    public static final String DEVICE_ATTRIBUTE = "adoMoney.sync.deviceId";

    private final SyncDeviceService deviceService;

    public SyncAuthenticationFilter(SyncDeviceService deviceService) {
        this.deviceService = deviceService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean loopback = isLoopback(request.getRemoteAddr());

        if (!path.startsWith("/api/sync")) {
            if (path.startsWith("/api/") && !loopback) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "API disponible solo desde el escritorio");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        if (path.equals("/api/sync/pair")) {
            filterChain.doFilter(request, response);
            return;
        }

        boolean desktopOnly = path.equals("/api/sync/status")
                || path.equals("/api/sync/pairing-sessions")
                || path.startsWith("/api/sync/devices/");
        if (desktopOnly) {
            if (!loopback) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "Disponible solo desde el escritorio");
                return;
            }
            filterChain.doFilter(request, response);
            return;
        }

        boolean deviceEndpoint = path.equals("/api/sync/push")
                || path.equals("/api/sync/changes")
                || path.equals("/api/sync/heartbeat");
        if (!deviceEndpoint) {
            reject(response, HttpServletResponse.SC_NOT_FOUND, "No encontrado");
            return;
        }

        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Token de dispositivo requerido");
            return;
        }
        String token = authorization.substring("Bearer ".length()).trim();
        var device = deviceService.authenticate(token);
        if (device.isEmpty()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "Token de dispositivo inválido o revocado");
            return;
        }
        request.setAttribute(DEVICE_ATTRIBUTE, device.get().getDeviceId());
        filterChain.doFilter(request, response);
    }

    private boolean isLoopback(String remoteAddress) {
        try {
            return InetAddress.getByName(remoteAddress).isLoopbackAddress();
        } catch (IOException | RuntimeException exception) {
            return false;
        }
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}
