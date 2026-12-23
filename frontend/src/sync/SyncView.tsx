import { useEffect, useRef, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import {
  createPairingSession,
  revokeSyncDevice,
  type SyncDevice,
  type SyncStatusResponse,
} from "../api";
import ConfirmDialog from "../ConfirmDialog";

interface SyncViewProps {
  status: SyncStatusResponse | null;
  error: string;
  loading: boolean;
  refreshing: boolean;
  onRefresh: () => Promise<void>;
  onNotify: (message: string) => void;
}

interface PairingDisplay {
  qrPayload: string;
  expiresAt: string;
}

const dateTimeFormatter = new Intl.DateTimeFormat("es-CO", {
  dateStyle: "medium",
  timeStyle: "short",
});

function formatDateTime(value: string | null): string {
  if (!value) return "Nunca";

  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : dateTimeFormatter.format(date);
}

function manualAddress(lanUrl: string, port: number): string {
  try {
    const url = new URL(lanUrl);
    if (url.port) return url.host;

    const hostname = url.hostname.includes(":") && !url.hostname.startsWith("[")
      ? `[${url.hostname}]`
      : url.hostname;
    return `${hostname}:${port}`;
  } catch {
    return lanUrl;
  }
}

export default function SyncView({
  status,
  error,
  loading,
  refreshing,
  onRefresh,
  onNotify,
}: SyncViewProps) {
  const [pairing, setPairing] = useState(false);
  const [pairingSession, setPairingSession] = useState<PairingDisplay | null>(null);
  const [pairingError, setPairingError] = useState("");
  const [pendingRevoke, setPendingRevoke] = useState<SyncDevice | null>(null);
  const [revoking, setRevoking] = useState(false);
  const [revokeError, setRevokeError] = useState("");
  const mountedRef = useRef(false);
  const pairingControllerRef = useRef<AbortController | null>(null);
  const revokeControllerRef = useRef<AbortController | null>(null);

  useEffect(() => {
    mountedRef.current = true;

    return () => {
      mountedRef.current = false;
      pairingControllerRef.current?.abort();
      revokeControllerRef.current?.abort();
    };
  }, []);

  async function handleCreatePairing(): Promise<void> {
    pairingControllerRef.current?.abort();
    const controller = new AbortController();
    pairingControllerRef.current = controller;

    setPairing(true);
    setPairingError("");
    setPairingSession(null);

    try {
      const session = await createPairingSession(controller.signal);
      if (!mountedRef.current || controller.signal.aborted) return;

      // El token se mantiene fuera del estado y del DOM: solo viaja dentro del QR.
      setPairingSession({ qrPayload: session.qrPayload, expiresAt: session.expiresAt });
      onNotify("Código QR de emparejamiento creado");
      await onRefresh();
    } catch (cause: unknown) {
      if (!mountedRef.current || controller.signal.aborted) return;
      setPairingError(
        cause instanceof Error
          ? cause.message
          : "No se pudo crear el emparejamiento",
      );
    } finally {
      if (mountedRef.current && pairingControllerRef.current === controller) {
        setPairing(false);
      }
    }
  }

  async function confirmRevoke(): Promise<void> {
    if (!pendingRevoke) return;

    const device = pendingRevoke;
    revokeControllerRef.current?.abort();
    const controller = new AbortController();
    revokeControllerRef.current = controller;

    setRevoking(true);
    setRevokeError("");

    try {
      await revokeSyncDevice(device.deviceId, controller.signal);
      if (!mountedRef.current || controller.signal.aborted) return;

      setPendingRevoke(null);
      onNotify(`Dispositivo «${device.deviceName}» desvinculado`);
      await onRefresh();
    } catch (cause: unknown) {
      if (!mountedRef.current || controller.signal.aborted) return;
      setRevokeError(
        cause instanceof Error
          ? cause.message
          : "No se pudo desvincular el dispositivo",
      );
    } finally {
      if (mountedRef.current && revokeControllerRef.current === controller) {
        setRevoking(false);
      }
    }
  }

  const manualAddresses = status
    ? Array.from(new Set(status.lanUrls.map((url) => manualAddress(url, status.port))))
    : [];

  return (
    <section className="panel sync-view" aria-labelledby="sync-title">
      <div className="plan-header">
        <div>
          <p className="label">Ado-Money en tu red local</p>
          <h2 id="sync-title">Sincronización</h2>
        </div>
        <div className="plan-actions">
          <button
            className="button secondary"
            type="button"
            disabled={refreshing}
            onClick={() => void onRefresh()}
          >
            {refreshing ? "Actualizando…" : "Actualizar estado"}
          </button>
          <button
            className="button"
            type="button"
            disabled={pairing}
            onClick={() => void handleCreatePairing()}
          >
            {pairing ? "Creando QR…" : "Emparejar Android"}
          </button>
        </div>
      </div>

      <p className="panel-hint">
        Empareja un Android y sincroniza mediante la red local. «Conectado» indica actividad
        reciente informada por el servidor, no una conexión permanente.
      </p>

      {error && (
        <p className="form-error" role="alert">
          No se pudo actualizar el estado de sincronización: {error}
        </p>
      )}

      <div className="sync-overview">
        <section className="sync-card" aria-labelledby="pairing-title">
          <h3 id="pairing-title">Emparejamiento</h3>
          {pairingSession ? (
            <div className="pairing-content">
              <div className="qr-frame">
                <QRCodeSVG
                  value={pairingSession.qrPayload}
                  size={224}
                  level="M"
                  includeMargin
                  aria-label="Código QR para emparejar Android"
                />
              </div>
              <div>
                <p>Escanea este código desde la app Ado-Money en Android.</p>
                <p className="field-hint">
                  El código caduca: {formatDateTime(pairingSession.expiresAt)}. El dispositivo
                  aparecerá abajo cuando complete el emparejamiento.
                </p>
              </div>
            </div>
          ) : (
            <div className="sync-empty">
              <p>
                {pairing
                  ? "Preparando un código QR seguro…"
                  : "Pulsa «Emparejar Android» para generar un código QR nuevo."}
              </p>
              <p className="field-hint">El código se crea únicamente cuando lo solicitas.</p>
            </div>
          )}
          {pairingError && <p className="form-error" role="alert">{pairingError}</p>}
        </section>

        <section className="sync-card" aria-labelledby="network-title">
          <h3 id="network-title">Acceso desde la red local</h3>
          {loading && !status ? (
            <p className="empty">Consultando la configuración de red…</p>
          ) : status ? (
            <div className="network-details">
              <dl className="sync-details">
                <div>
                  <dt>Descubrimiento mDNS</dt>
                  <dd>{status.mdnsAdvertising ? "Activo" : "Inactivo"}</dd>
                </div>
                <div>
                  <dt>Servicio mDNS</dt>
                  <dd><code>{status.mdnsService || "No disponible"}</code></dd>
                </div>
                <div>
                  <dt>Puerto</dt>
                  <dd>{status.port}</dd>
                </div>
                <div>
                  <dt>ID de este equipo</dt>
                  <dd><code>{status.hostId}</code></dd>
                </div>
              </dl>

              <div className="network-urls">
                <h4>Direcciones LAN</h4>
                {status.lanUrls.length > 0 ? (
                  <ul>
                    {status.lanUrls.map((url) => (
                      <li key={url}>
                        <a href={url} target="_blank" rel="noreferrer">{url}</a>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="empty">El backend no ha publicado direcciones LAN.</p>
                )}
              </div>

              <div className="network-urls">
                <h4>Conexión manual en Android</h4>
                <p className="field-hint">
                  Si el descubrimiento automático falla, introduce una de estas direcciones
                  IP:puerto en Android:
                </p>
                {manualAddresses.length > 0 ? (
                  <ul className="manual-addresses">
                    {manualAddresses.map((address) => (
                      <li key={address}><code>{address}</code></li>
                    ))}
                  </ul>
                ) : (
                  <p className="empty">No hay una dirección manual disponible todavía.</p>
                )}
              </div>
            </div>
          ) : (
            <p className="empty">
              La información de red no está disponible. Revisa el backend y actualiza el estado.
            </p>
          )}
        </section>
      </div>

      <section className="sync-devices-section" aria-labelledby="devices-title">
        <div className="sync-section-heading">
          <h3 id="devices-title">Dispositivos Android</h3>
          {status && <span className="plan-status">{status.devices.length} emparejados</span>}
        </div>

        {loading && !status ? (
          <p className="empty">Buscando dispositivos emparejados…</p>
        ) : !status ? (
          <p className="empty">No se pudo comprobar si hay dispositivos emparejados.</p>
        ) : status.devices.length === 0 ? (
          <div className="sync-empty not-paired">
            <strong>No hay ningún Android emparejado</strong>
            <p>Genera un QR y completa el emparejamiento desde el teléfono para verlo aquí.</p>
          </div>
        ) : (
          <div className="sync-devices">
            {status.devices.map((device) => (
              <article className="sync-device" key={device.deviceId}>
                <div className="sync-device-heading">
                  <div>
                    <h4>{device.deviceName}</h4>
                    <code>{device.deviceId}</code>
                  </div>
                  <span className={`badge ${device.connected ? "income" : "expense"}`}>
                    {device.connected ? "Conectado" : "Desconectado"}
                  </span>
                </div>

                <dl className="sync-details device-details">
                  <div>
                    <dt>Última actividad</dt>
                    <dd>{formatDateTime(device.lastSeenAt)}</dd>
                  </div>
                  <div>
                    <dt>Última sincronización</dt>
                    <dd>{formatDateTime(device.lastSyncAt)}</dd>
                  </div>
                  <div>
                    <dt>Outbox pendiente (último reporte)</dt>
                    <dd>{device.pendingOutbox}</dd>
                  </div>
                  <div>
                    <dt>Última secuencia recibida</dt>
                    <dd>{device.lastPulledSeq}</dd>
                  </div>
                  <div>
                    <dt>Versión de la app</dt>
                    <dd>{device.appVersion ?? "No informada"}</dd>
                  </div>
                </dl>

                <button
                  className="button danger compact"
                  type="button"
                  aria-label={`Desvincular ${device.deviceName}`}
                  onClick={() => {
                    setRevokeError("");
                    setPendingRevoke(device);
                  }}
                >
                  Desvincular
                </button>
              </article>
            ))}
          </div>
        )}
      </section>

      {pendingRevoke && (
        <ConfirmDialog
          title="Desvincular Android"
          message={`¿Desvincular «${pendingRevoke.deviceName}»? El teléfono dejará de poder sincronizarse con este equipo.`}
          confirmLabel="Desvincular"
          danger
          busy={revoking}
          error={revokeError}
          onCancel={() => {
            if (revoking) return;
            setPendingRevoke(null);
            setRevokeError("");
          }}
          onConfirm={() => void confirmRevoke()}
        />
      )}
    </section>
  );
}
