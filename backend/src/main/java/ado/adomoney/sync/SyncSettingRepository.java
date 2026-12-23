package ado.adomoney.sync;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SyncSettingRepository extends JpaRepository<SyncSetting, String> {
}
