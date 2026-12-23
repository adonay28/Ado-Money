package ado.adomoney.sync;

import org.springframework.stereotype.Service;

@Service
public class SyncPushService {

    private final SyncMutationService mutationService;
    private final SyncDeviceService deviceService;

    public SyncPushService(SyncMutationService mutationService, SyncDeviceService deviceService) {
        this.mutationService = mutationService;
        this.deviceService = deviceService;
    }

    public SyncContracts.PushResponse push(String deviceId, SyncContracts.PushRequest request) {
        deviceService.markSyncActivity(deviceId);
        var results = request.operations().stream()
                .map(operation -> mutationService.process(deviceId, operation))
                .toList();
        return new SyncContracts.PushResponse(results);
    }
}
