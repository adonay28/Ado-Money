package ado.adomoney.sync;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SyncDeviceRepository extends JpaRepository<SyncDevice, String> {

    Optional<SyncDevice> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    Optional<SyncDevice> findByDeviceIdAndRevokedAtIsNull(String deviceId);

    List<SyncDevice> findAllByRevokedAtIsNullOrderByDeviceNameAsc();
}
