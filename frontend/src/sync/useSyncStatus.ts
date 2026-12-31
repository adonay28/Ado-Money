import { useCallback, useEffect, useRef, useState } from "react";
import { fetchSyncStatus, type SyncStatusResponse } from "../api";

const POLL_INTERVAL_MS = 5000;

export interface SyncState {
  status: SyncStatusResponse | null;
  error: string;
  loading: boolean;
  refreshing: boolean;
  refresh: () => Promise<void>;
}

export default function useSyncStatus(): SyncState {
  const [status, setStatus] = useState<SyncStatusResponse | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const mountedRef = useRef(false);
  const controllerRef = useRef<AbortController | null>(null);
  const requestIdRef = useRef(0);

  const refresh = useCallback(async (): Promise<void> => {
    controllerRef.current?.abort();

    const controller = new AbortController();
    const requestId = ++requestIdRef.current;
    controllerRef.current = controller;

    if (mountedRef.current) setRefreshing(true);

    try {
      const nextStatus = await fetchSyncStatus(controller.signal);
      if (!mountedRef.current || requestId !== requestIdRef.current) return;

      setStatus(nextStatus);
      setError("");
    } catch (cause: unknown) {
      if (
        controller.signal.aborted ||
        !mountedRef.current ||
        requestId !== requestIdRef.current
      ) {
        return;
      }

      setError(
        cause instanceof Error
          ? cause.message
          : "No se pudo consultar el estado de sincronización",
      );
    } finally {
      if (mountedRef.current && requestId === requestIdRef.current) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    mountedRef.current = true;
    void refresh();

    const interval = window.setInterval(() => {
      if (document.visibilityState === "visible") void refresh();
    }, POLL_INTERVAL_MS);

    function handleVisibilityChange(): void {
      if (document.visibilityState === "visible") void refresh();
    }

    document.addEventListener("visibilitychange", handleVisibilityChange);

    return () => {
      mountedRef.current = false;
      window.clearInterval(interval);
      document.removeEventListener("visibilitychange", handleVisibilityChange);
      controllerRef.current?.abort();
      controllerRef.current = null;
      requestIdRef.current += 1;
    };
  }, [refresh]);

  return { status, error, loading, refreshing, refresh };
}
