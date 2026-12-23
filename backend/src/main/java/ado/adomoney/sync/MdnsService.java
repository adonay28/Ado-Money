package ado.adomoney.sync;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import javax.jmdns.JmmDNS;
import javax.jmdns.NetworkTopologyEvent;
import javax.jmdns.NetworkTopologyListener;
import javax.jmdns.ServiceInfo;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

@Service
public class MdnsService {

    private static final Logger log = LoggerFactory.getLogger(MdnsService.class);

    private final SyncHostService hostService;
    private final MdnsState state;
    private final boolean enabled;
    private final NetworkTopologyListener topologyListener;
    private JmmDNS jmmDNS;

    public MdnsService(
            SyncHostService hostService,
            MdnsState state,
            @Value("${ado.money.sync.mdns.enabled:true}") boolean enabled) {
        this.hostService = hostService;
        this.state = state;
        this.enabled = enabled;
        this.topologyListener = new NetworkTopologyListener() {
            @Override
            public void inetAddressAdded(NetworkTopologyEvent event) {
                updateAdvertisingState();
            }

            @Override
            public void inetAddressRemoved(NetworkTopologyEvent event) {
                updateAdvertisingState();
            }
        };
    }

    @EventListener(ApplicationReadyEvent.class)
    public synchronized void start() {
        if (!enabled || jmmDNS != null) {
            return;
        }
        try {
            if (!hasMulticastRoute()) {
                state.setAdvertising(false);
                log.warn("mDNS no está disponible en esta red (multidifusión sin ruta); usa IP:puerto manual");
                return;
            }
            jmmDNS = JmmDNS.Factory.getInstance();
            jmmDNS.addNetworkTopologyListener(topologyListener);
            String hostId = hostService.getHostId();
            ServiceInfo serviceInfo = ServiceInfo.create(
                    MdnsState.SERVICE_TYPE,
                    "Ado-Money-" + hostId.substring(0, 8),
                    hostService.getPort(),
                    "path=/api/sync");
            jmmDNS.registerService(serviceInfo);
            updateAdvertisingState();
            log.info("Servicio LAN anunciado por mDNS en el puerto {}", hostService.getPort());
        } catch (IOException | RuntimeException exception) {
            state.setAdvertising(false);
            log.warn("No se pudo anunciar Ado-Money por mDNS; usa IP:puerto manual: {}", exception.getMessage());
            closeQuietly();
        }
    }

    private boolean hasMulticastRoute() {
        byte[] query = mdnsPtrQuery(MdnsState.SERVICE_TYPE);
        for (InetAddress address : hostService.lanAddresses()) {
            try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress(address, 0))) {
                socket.setSoTimeout(200);
                socket.send(new DatagramPacket(query, query.length, new InetSocketAddress("224.0.0.251", 5353)));
                return true;
            } catch (IOException | RuntimeException exception) {
                log.debug("Sin ruta de multidifusión por {}: {}", address.getHostAddress(), exception.getMessage());
            }
        }
        return false;
    }

    private static byte[] mdnsPtrQuery(String serviceType) {
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream dns = new DataOutputStream(buffer);
            dns.writeShort(0); // ID
            dns.writeShort(0); // flags
            dns.writeShort(1); // questions
            dns.writeShort(0); // answers
            dns.writeShort(0); // authority
            dns.writeShort(0); // additional
            for (String label : serviceType.split("\\.")) {
                if (label.isEmpty()) {
                    continue;
                }
                byte[] bytes = label.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                dns.writeByte(bytes.length);
                dns.write(bytes);
            }
            dns.writeByte(0);
            dns.writeShort(12); // PTR
            dns.writeShort(1); // IN
            dns.flush();
            return buffer.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo construir la consulta mDNS", exception);
        }
    }

    @PreDestroy
    public synchronized void stop() {
        closeQuietly();
        state.setAdvertising(false);
    }

    private void updateAdvertisingState() {
        JmmDNS current = jmmDNS;
        if (current == null) {
            state.setAdvertising(false);
            return;
        }
        try {
            state.setAdvertising(current.getInetAddresses().length > 0);
        } catch (IOException | RuntimeException exception) {
            state.setAdvertising(false);
        }
    }

    private void closeQuietly() {
        JmmDNS current = jmmDNS;
        jmmDNS = null;
        if (current == null) {
            return;
        }
        try {
            current.removeNetworkTopologyListener(topologyListener);
            current.unregisterAllServices();
            current.close();
        } catch (IOException | RuntimeException exception) {
            log.debug("Error al detener mDNS", exception);
        }
    }
}
