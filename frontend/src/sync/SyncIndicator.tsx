import type { SyncStatusResponse } from "../api";

interface SyncIndicatorProps {
  status: SyncStatusResponse | null;
  error: string;
  loading: boolean;
}

export default function SyncIndicator({ status, error, loading }: SyncIndicatorProps) {
  const devices = status?.devices ?? [];
  const connected = devices.some((device) => device.connected);

  const label = connected
    ? "Android: Conectado"
    : devices.length > 0
      ? "Android: Desconectado"
      : loading && !status
        ? "Android: Comprobando estado…"
        : error && !status
          ? "Android: Estado no disponible"
          : "Android: Sin emparejar";
  const tone = connected ? "ok" : devices.length > 0 || (error && !status) ? "error" : "pending";

  return (
    <div
      className="status-indicator android-status-indicator"
      title={label}
      data-tooltip={label}
      aria-live="polite"
    >
      <span className="android-status-label" aria-hidden="true">Android</span>
      <span className={`status-dot ${tone}`} aria-hidden="true" />
      <span className="sr-only">{label}</span>
    </div>
  );
}
