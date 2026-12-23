package ado.adomoney.sync;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import javax.jmdns.JmDNS;
import javax.jmdns.ServiceInfo;
import java.io.IOException;

@Service
public class MdnsService {

    private static final Logger log = LoggerFactory.getLogger(MdnsService.class);

    private final SyncHostService hostService;
    private final MdnsState state;
    private final boolean enabled;
    private JmDNS jmdns;

    public MdnsService(
            SyncHostService hostService,
            MdnsState state,
            @Value("${ado.money.sync.mdns.enabled:true}") boolean enabled) {
        this.hostService = hostService;
        this.state = state;
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (!enabled || jmdns != null) {
            return;
        }
        try {
            jmdns = JmDNS.create();
            String hostId = hostService.getHostId();
            ServiceInfo serviceInfo = ServiceInfo.create(
                    MdnsState.SERVICE_TYPE,
                    "Ado-Money-" + hostId.substring(0, 8),
                    hostService.getPort(),
                    "path=/api/sync");
            jmdns.registerService(serviceInfo);
            state.setAdvertising(true);
            log.info("Servicio LAN anunciado por mDNS en el puerto {}", hostService.getPort());
        } catch (IOException | RuntimeException exception) {
            state.setAdvertising(false);
            log.warn("No se pudo anunciar Ado-Money por mDNS; usa IP:puerto manual: {}", exception.getMessage());
            closeQuietly();
        }
    }

    @PreDestroy
    public synchronized void stop() {
        closeQuietly();
        state.setAdvertising(false);
    }

    private void closeQuietly() {
        if (jmdns == null) {
            return;
        }
        try {
            jmdns.unregisterAllServices();
            jmdns.close();
        } catch (IOException | RuntimeException exception) {
            log.debug("Error al detener mDNS", exception);
        } finally {
            jmdns = null;
        }
    }
}
