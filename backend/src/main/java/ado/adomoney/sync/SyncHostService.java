package ado.adomoney.sync;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SyncHostService {

    private static final String HOST_ID_KEY = "sync.host.id";

    private final SyncSettingRepository settingRepository;
    private final PairingSessionService pairingSessionService;
    private final ObjectMapper objectMapper;
    private final int port;

    public SyncHostService(
            SyncSettingRepository settingRepository,
            PairingSessionService pairingSessionService,
            ObjectMapper objectMapper,
            @Value("${server.port:8080}") int port) {
        this.settingRepository = settingRepository;
        this.pairingSessionService = pairingSessionService;
        this.objectMapper = objectMapper;
        this.port = port;
    }

    @Transactional
    public String getHostId() {
        return settingRepository.findById(HOST_ID_KEY)
                .map(SyncSetting::getValue)
                .orElseGet(() -> settingRepository.saveAndFlush(
                        new SyncSetting(HOST_ID_KEY, UUID.randomUUID().toString())).getValue());
    }

    public int getPort() {
        return port;
    }

    public SyncContracts.PairingSessionResponse createPairingSession() {
        PairingSessionService.Session session = pairingSessionService.create();
        Map<String, Object> qr = new LinkedHashMap<>();
        qr.put("v", 1);
        qr.put("service", MdnsState.SERVICE_TYPE);
        qr.put("port", port);
        qr.put("pairingToken", session.token());
        qr.put("expiresAt", session.expiresAt());
        qr.put("hostId", getHostId());
        return new SyncContracts.PairingSessionResponse(
                session.token(),
                session.expiresAt(),
                objectMapper.writeValueAsString(qr));
    }

    public List<String> lanUrls() {
        return lanAddresses().stream()
                .map(address -> "http://" + address.getHostAddress() + ":" + port)
                .distinct()
                .sorted()
                .toList();
    }

    List<InetAddress> lanAddresses() {
        List<InetAddress> addresses = new ArrayList<>();
        try {
            var interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface networkInterface = interfaces.nextElement();
                if (!networkInterface.isUp() || networkInterface.isLoopback()) {
                    continue;
                }
                var interfaceAddresses = networkInterface.getInetAddresses();
                while (interfaceAddresses.hasMoreElements()) {
                    InetAddress address = interfaceAddresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        addresses.add(address);
                    }
                }
            }
        } catch (SocketException ignored) {
            // El emparejamiento manual sigue disponible aunque no se enumeren interfaces.
        }
        return addresses;
    }
}
