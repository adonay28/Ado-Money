import { useEffect, useRef, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { createPairingSession, revokeSyncDevice, type SyncDevice } from "../api";
import ConfirmDialog from "../ConfirmDialog";
import { PhoneIcon, PlusIcon, SyncIcon, UnlinkIcon } from "../ui/icons";
import { EmptyState, ErrorState, Skeleton } from "../ui/StateMessage";
import type { SyncState } from "./useSyncStatus";

interface SyncViewProps {
  sync: SyncState;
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

function pairedLabel(count: number): string {
  return `${count} ${count === 1 ? "emparejado" : "emparejados"}`;
}

export default function SyncView({ sync, onNotify }: SyncViewProps) {
  const { status, error, refreshing, refresh } = sync;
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
      await refresh();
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
      await refresh();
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

  function renderDevices() {
    if (!status) {
      return error ? (
        <ErrorState
          title="No se pudo comprobar si hay dispositivos emparejados"
          message={error}
          onRetry={() => void refresh()}
        />
      ) : (
        <Skeleton label="Buscando dispositivos emparejados…" rows={3} />
      );
    }

    if (status.devices.length === 0) {
      return (
        <EmptyState icon={<PhoneIcon />} title="No hay ningún Android emparejado">
          Genera un QR y completa el emparejamiento desde el teléfono para verlo aquí.
        </EmptyState>
      );
    }

    return (
      <ul className="sync-devices">
        {status.devices.map((device) => (
          <li className="sync-device" key={device.deviceId}>
            <div className="sync-device-heading">
              <div>
                <h3>{device.deviceName}</h3>
                <code>{device.deviceId}</code>
              </div>
              <span className={`badge ${device.connected ? "income" : "expense"}`}>
                {device.connected ? "Conectado" : "Desconectado"}
              </span>
            </div>

            <dl className="sync-details">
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
              className="button secondary compact"
              type="button"
              aria-label={`Desvincular ${device.deviceName}`}
              onClick={() => {
                setRevokeError("");
                setPendingRevoke(device);
              }}
            >
              <UnlinkIcon />
              Desvincular
            </button>
          </li>
        ))}
      </ul>
    );
  }

  return (
    <div className="sync-view">
      <section className="panel" aria-labelledby="sync-title">
        <header className="panel-header">
          <div>
            <h2 id="sync-title">Sincronización</h2>
            <p>
              Empareja un Android y sincroniza por la red local. «Conectado» indica actividad
              reciente, no una conexión permanente.
            </p>
          </div>
          <div className="sync-actions">
            <button
              className="button secondary"
              type="button"
              disabled={refreshing}
              onClick={() => void refresh()}
            >
              <SyncIcon />
              Actualizar estado
            </button>
            <button
              className="button income"
              type="button"
              disabled={pairing}
              onClick={() => void handleCreatePairing()}
            >
              <PlusIcon />
              {pairing ? "Creando QR…" : "Emparejar Android"}
            </button>
          </div>
        </header>
      </section>

      {error && status && (
        <p className="alert" role="alert">
          <span>No se pudo actualizar el estado de sincronización: {error}</span>
          <button
            className="button secondary compact"
            type="button"
            onClick={() => void refresh()}
          >
            Reintentar
          </button>
        </p>
      )}

      <div className="sync-overview">
        <section className="panel" aria-labelledby="pairing-title">
          <header className="panel-header">
            <h2 id="pairing-title">Emparejamiento</h2>
          </header>
          <div className="sync-body">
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
              <div role="status">
                <p>
                  {pairing
                    ? "Preparando un código QR seguro…"
                    : "Pulsa «Emparejar Android» para generar un código QR nuevo."}
                </p>
                <p className="field-hint">El código se crea únicamente cuando lo solicitas.</p>
              </div>
            )}
            {pairingError && <p className="form-error" role="alert">{pairingError}</p>}
          </div>
        </section>

        <section className="panel" aria-labelledby="network-title">
          <header className="panel-header">
            <h2 id="network-title">Acceso desde la red local</h2>
          </header>
          {status ? (
            <div className="sync-body">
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

              <div className="sync-addresses">
                <h3>Direcciones LAN</h3>
                {status.lanUrls.length > 0 ? (
                  <ul>
                    {status.lanUrls.map((url) => (
                      <li key={url}>
                        <a href={url} target="_blank" rel="noreferrer">{url}</a>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <p className="field-hint">El backend no ha publicado direcciones LAN.</p>
                )}
              </div>

              <div className="sync-addresses">
                <h3>Conexión manual en Android</h3>
                {manualAddresses.length > 0 ? (
                  <>
                    <p className="field-hint">
                      Si el descubrimiento automático falla, introduce una de estas direcciones
                      IP:puerto en Android:
                    </p>
                    <ul>
                      {manualAddresses.map((address) => (
                        <li key={address}><code>{address}</code></li>
                      ))}
                    </ul>
                  </>
                ) : (
                  <p className="field-hint">No hay una dirección manual disponible todavía.</p>
                )}
              </div>
            </div>
          ) : error ? (
            <div className="sync-body">
              <p className="field-hint">
                La información de red no está disponible. Revisa el backend y actualiza el estado.
              </p>
            </div>
          ) : (
            <Skeleton label="Consultando la configuración de red…" rows={3} />
          )}
        </section>
      </div>

      <section className="panel" aria-labelledby="devices-title">
        <header className="panel-header">
          <div>
            <h2 id="devices-title">Dispositivos Android</h2>
            {status && <p>{pairedLabel(status.devices.length)}</p>}
          </div>
        </header>
        {renderDevices()}
      </section>

      {pendingRevoke && (
        <ConfirmDialog
          title="Desvincular Android"
          message={`¿Desvincular «${pendingRevoke.deviceName}»? El teléfono dejará de poder sincronizarse con este equipo.`}
          confirmLabel="Desvincular"
          busyLabel="Desvinculando…"
          icon={<UnlinkIcon />}
          busy={revoking}
          error={revokeError}
          onCancel={() => {
            setPendingRevoke(null);
            setRevokeError("");
          }}
          onConfirm={() => void confirmRevoke()}
        />
      )}
    </div>
  );
}
