import { useCallback, useEffect, useState } from "react";
import {
  fetchDebts,
  fetchFixedExpenses,
  fetchHealth,
  fetchInitialPeriod,
  fetchPeriods,
  fetchPlan,
  type DebtResponse,
  type FixedExpenseResponse,
  type PeriodResponse,
  type PlanResponse,
} from "./api";
import DebtsView from "./debts/DebtsView";
import ScreenNav, { type Screen } from "./navigation/ScreenNav";
import PeriodTabs from "./periods/PeriodTabs";
import PlanView from "./periods/PlanView";
import Toast from "./Toast";

export default function App() {
  const [status, setStatus] = useState("Conectando con el backend…");
  const [periods, setPeriods] = useState<PeriodResponse[]>([]);
  const [selectedPeriodId, setSelectedPeriodId] = useState<number | null>(null);
  const [plan, setPlan] = useState<PlanResponse | null>(null);
  const [fixedExpenses, setFixedExpenses] = useState<FixedExpenseResponse[]>([]);
  const [debts, setDebts] = useState<DebtResponse[]>([]);
  const [screen, setScreen] = useState<Screen>("planificacion");
  const [loadingPlan, setLoadingPlan] = useState(false);
  const [planError, setPlanError] = useState("");
  const [toast, setToast] = useState("");

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(""), 3500);
    return () => window.clearTimeout(timer);
  }, [toast]);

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

  const reloadFixedExpenses = useCallback(() => {
    fetchFixedExpenses()
      .then(setFixedExpenses)
      .catch((cause: unknown) => {
        setToast(
          cause instanceof Error
            ? cause.message
            : "No se pudieron cargar los gastos fijos",
        );
      });
  }, []);

  useEffect(() => {
    reloadFixedExpenses();
  }, [reloadFixedExpenses]);

  const reloadDebts = useCallback(() => {
    fetchDebts()
      .then(setDebts)
      .catch((cause: unknown) => {
        setToast(
          cause instanceof Error
            ? cause.message
            : "No se pudieron cargar las deudas",
        );
      });
  }, []);

  useEffect(() => {
    reloadDebts();
  }, [reloadDebts]);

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

  const statusTone = status.includes("ok")
    ? "ok"
    : status.includes("no disponible")
      ? "error"
      : "pending";

  return (
    <main className="shell">
      <header>
        <p className="eyebrow">Finanzas personales</p>
        <h1>Ado-Money</h1>
      </header>

      <div
        className="status-indicator"
        title="Estado del backend"
        data-tooltip="Estado del backend"
        aria-live="polite"
      >
        <span className={`status-dot ${statusTone}`} aria-hidden="true" />
        <span className="sr-only">{status}</span>
      </div>

      <ScreenNav active={screen} onSelect={setScreen} />

      {screen === "planificacion" ? (
        <>
          <PeriodTabs
            periods={periods}
            selectedId={selectedPeriodId}
            onSelect={setSelectedPeriodId}
            onCreated={handlePeriodCreated}
            onNotify={setToast}
          />

          <PlanView
            periods={periods}
            plan={plan}
            loading={loadingPlan}
            error={planError}
            fixedExpenses={fixedExpenses}
            onFixedExpensesChanged={reloadFixedExpenses}
            onMovementCreated={handleMovementCreated}
            onNotify={setToast}
          />
        </>
      ) : (
        <DebtsView debts={debts} onChanged={reloadDebts} onNotify={setToast} />
      )}

      {toast && <Toast message={toast} onClose={() => setToast("")} />}
    </main>
  );
}
