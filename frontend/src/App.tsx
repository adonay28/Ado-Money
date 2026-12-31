import { useCallback, useEffect, useMemo, useState } from "react";
import {
  fetchCategories,
  fetchDebts,
  fetchFixedExpenses,
  fetchHealth,
  fetchInitialPeriod,
  fetchMovements,
  fetchPeriods,
  fetchPlan,
  type PeriodResponse,
} from "./api";
import CategoriesView from "./categories/CategoriesView";
import DebtsView from "./debts/DebtsView";
import AppHeader, { type Screen } from "./navigation/AppHeader";
import { totalsByPeriod } from "./periods/history";
import PeriodStrip from "./periods/PeriodStrip";
import PlanView from "./periods/PlanView";
import SyncView from "./sync/SyncView";
import useSyncStatus from "./sync/useSyncStatus";
import Toast from "./Toast";
import { useResource } from "./useResource";

const NO_PERIODS: PeriodResponse[] = [];

export default function App() {
  const [selectedPeriodId, setSelectedPeriodId] = useState<string | null>(null);
  const [screen, setScreen] = useState<Screen>("planificacion");
  const [toast, setToast] = useState("");

  const loadPeriods = useCallback(async (signal: AbortSignal) => {
    const [periodList, initial] = await Promise.all([
      fetchPeriods(signal),
      fetchInitialPeriod(signal),
    ]);
    if (!signal.aborted) {
      setSelectedPeriodId((current) => current ?? initial?.id ?? periodList[0]?.id ?? null);
    }
    return periodList;
  }, []);

  const loadPlan = useCallback(
    async (signal: AbortSignal) =>
      selectedPeriodId === null ? null : fetchPlan(selectedPeriodId, signal),
    [selectedPeriodId],
  );

  const health = useResource(fetchHealth, "Backend no disponible");
  const periods = useResource(loadPeriods, "No se pudieron cargar las quincenas");
  const plan = useResource(loadPlan, "No se pudo cargar la planificación");
  const movements = useResource(fetchMovements, "No se pudo cargar el historial");
  const fixedExpenses = useResource(fetchFixedExpenses, "No se pudieron cargar los gastos fijos");
  const categories = useResource(fetchCategories, "No se pudieron cargar las categorías");
  const debts = useResource(fetchDebts, "No se pudieron cargar las deudas");

  const sync = useSyncStatus();

  useEffect(() => {
    if (!toast) return;
    const timer = window.setTimeout(() => setToast(""), 3500);
    return () => window.clearTimeout(timer);
  }, [toast]);

  const totals = useMemo(
    () => (movements.data && !movements.error ? totalsByPeriod(movements.data) : null),
    [movements.data, movements.error],
  );

  const periodList = periods.data ?? NO_PERIODS;

  async function reloadPlan(): Promise<void> {
    await Promise.all([plan.reload(), movements.reload()]);
  }

  async function reloadCategorized(): Promise<void> {
    await Promise.all([categories.reload(), fixedExpenses.reload(), reloadPlan()]);
  }

  function retryAll(): void {
    for (const resource of [health, periods, plan, movements, fixedExpenses, categories, debts]) {
      void resource.reload();
    }
  }

  function handlePeriodCreated(period: PeriodResponse): void {
    setSelectedPeriodId(period.id);
    void periods.reload();
  }

  const backendStatus = health.data?.status === "ok" && !health.error
    ? "ok"
    : health.error || health.data
      ? "error"
      : "pending";

  return (
    <div className="shell">
      <AppHeader active={screen} status={backendStatus} sync={sync} onSelect={setScreen} />

      <main id="contenido" tabIndex={-1}>
        {screen === "planificacion" ? (
          <>
            {periods.data && (
              <PeriodStrip
                periods={periodList}
                selectedId={selectedPeriodId}
                onSelect={setSelectedPeriodId}
                onCreated={handlePeriodCreated}
                onNotify={setToast}
              />
            )}

            <PlanView
              key={plan.data?.periodId ?? "sin-quincena"}
              periods={periodList}
              selectedPeriodId={selectedPeriodId}
              plan={plan.data}
              loading={periods.loading || plan.loading}
              error={(periods.data ? "" : periods.error) || plan.error}
              totals={totals}
              fixedExpenses={fixedExpenses}
              categories={categories}
              onPlanChanged={reloadPlan}
              onRetry={retryAll}
              onNotify={setToast}
            />
          </>
        ) : screen === "deudas" ? (
          <DebtsView debts={debts} onRetry={retryAll} onNotify={setToast} />
        ) : screen === "categorias" ? (
          <CategoriesView
            categories={categories}
            onDeleted={reloadCategorized}
            onRetry={retryAll}
            onNotify={setToast}
          />
        ) : (
          <SyncView sync={sync} onNotify={setToast} />
        )}
      </main>

      <Toast message={toast} onClose={() => setToast("")} />
    </div>
  );
}
