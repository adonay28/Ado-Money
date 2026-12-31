import { PhoneIcon } from "../ui/icons";
import type { SyncState } from "./useSyncStatus";

function describe({ status, error, loading }: SyncState): { tone: string; label: string } {
  if (status) {
    if (status.devices.some((device) => device.connected)) {
      return { tone: "connected", label: "Android conectado" };
    }
    return status.devices.length > 0
      ? { tone: "disconnected", label: "Android desconectado" }
      : { tone: "unpaired", label: "Android sin emparejar" };
  }
  if (loading) return { tone: "unpaired", label: "Comprobando Android…" };
  return error
    ? { tone: "error", label: "Estado de Android no disponible" }
    : { tone: "unpaired", label: "Android sin emparejar" };
}

export default function SyncIndicator({ sync }: { sync: SyncState }) {
  const { tone, label } = describe(sync);

  return (
    <p className={`sync-status ${tone}`} role="status" title={label}>
      <span className="status-dot" aria-hidden="true" />
      <PhoneIcon />
      <span className="status-text">{label}</span>
    </p>
  );
}
