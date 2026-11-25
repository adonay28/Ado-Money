import { useCallback, useEffect, useState } from "react";
import {
  fetchHealth,
  fetchInitialPeriod,
  fetchPeriods,
  fetchPlan,
  type PeriodResponse,
  type PlanResponse,
} from "./api";
import PeriodTabs from "./periods/PeriodTabs";
import PlanView from "./periods/PlanView";

export default function App() {
  const [status, setStatus] = useState("Conectando con el backend…");
  const [periods, setPeriods] = useState<PeriodResponse[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState<number | null>(null);
  const [plan, setPlan] = useState<PlanResponse | null>(null);
  const [loadingPlan, setLoadingPlan] = useState(false);
  const [planError, setPlanError] = useState("");

  useEffect(() => {
    const controller = new AbortController();

    fetchHealth(controller.signal)
      .then((health) => setStatus(`${health.application}: ${health.status}`))
      .catch((cause: unknown) => {
        if (cause instanceof DOMException && cause.name === "AbortError") return;
        setStatus("Backend no disponible");
      });

    Promise.all([
      fetchPeriods(controller.signal),
      fetchInitialPeriod(controller.signal),
    ])
      .then(([periodList, initial]) => {
        setPeriods(periodList);
        setSelectedPeriodId(initial?.id ?? periodList[0]?.id ?? null);
      })
      .catch((cause: unknown) => {
        if (cause instanceof DOMException && cause.name === "AbortError") return;
        setPlanError(cause instanceof Error ? cause.message : "No se pudieron cargar las quincenas");
      });

    return () => controller.abort();
  }, []);

  const loadPlan = useCallback((periodId: number, signal?: AbortSignal) => {
    setLoadingPlan(true);
    return fetchPlan(periodId, signal)
      .then((nextPlan) => {
        setPlan(nextPlan);
        setPlanError("");
      })
      .catch((cause: unknown) => {
        if (cause instanceof DOMException && cause.name === "AbortError") return;
        setPlanError(cause instanceof Error ? cause.message : "No se pudo cargar la planificación");
      })
      .finally(() => {
        if (!signal?.aborted) setLoadingPlan(false);
      });
  }, []);

  useEffect(() => {
    if (selectedPeriodId === null) {
      setPlan(null);
      return;
    }

    const controller = new AbortController();
    loadPlan(selectedPeriodId, controller.signal);
    return () => controller.abort();
  }, [selectedPeriodId, loadPlan]);

  function handlePeriodCreated(period: PeriodResponse): void {
    setPeriods((current) =>
      [...current, period].sort((a, b) => a.startDate.localeCompare(b.startDate)));
    setSelectedPeriodId(period.id);
  }

  function handleMovementCreated(): void {
    if (selectedPeriodId !== null) loadPlan(selectedPeriodId);
  }

  return (
    <main className="shell">
      <header>
        <p className="eyebrow">Finanzas personales</p>
        <h1>Ado-Money</h1>
        <p className="subtitle">Planificación quincenal en COP con soporte para USD.</p>
      </header>

      <section className="status-card" aria-live="polite">
        <span className="status-dot" aria-hidden="true" />
        <div>
          <p className="label">Estado del backend</p>
          <p className="status-text">{status}</p>
        </div>
      </section>

      <PeriodTabs
        periods={periods}
        selectedId={selectedPeriodId}
        onSelect={setSelectedPeriodId}
        onCreated={handlePeriodCreated}
      />

      <PlanView
        plan={plan}
        loading={loadingPlan}
        error={planError}
        onMovementCreated={handleMovementCreated}
      />

      <footer>
        <p>Spring Boot + React + SQLite</p>
        <p>Primer periodo previsto: 2026-11-27</p>
      </footer>
    </main>
  );
}
