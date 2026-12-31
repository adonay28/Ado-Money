import { useCallback, useEffect, useRef, useState } from "react";

export interface Resource<T> {
  data: T | null;
  loading: boolean;
  error: string;
  reload: () => Promise<void>;
}

/**
 * Carga datos de la API y conserva los últimos válidos mientras se actualizan.
 * `load` debe ser estable: al cambiar, se cancela la petición en curso y se vuelve a cargar.
 */
export function useResource<T>(
  load: (signal: AbortSignal) => Promise<T>,
  fallbackError: string,
): Resource<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const controllerRef = useRef<AbortController | null>(null);

  const reload = useCallback(async () => {
    controllerRef.current?.abort();
    const controller = new AbortController();
    controllerRef.current = controller;
    setLoading(true);

    try {
      const next = await load(controller.signal);
      if (controller.signal.aborted) return;
      setData(next);
      setError("");
    } catch (cause: unknown) {
      if (controller.signal.aborted) return;
      setError(cause instanceof Error ? cause.message : fallbackError);
    }
    setLoading(false);
  }, [load, fallbackError]);

  useEffect(() => {
    void reload();
    return () => controllerRef.current?.abort();
  }, [reload]);

  return { data, loading, error, reload };
}
