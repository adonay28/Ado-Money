export type MovementType = "EXPENSE" | "INCOME";
export type MovementCurrency = "COP" | "USD" | "EUR";

export interface HealthResponse {
  application: string;
  status: string;
}

export interface CreateMovementRequest {
  type: MovementType;
  date?: string;
  description: string;
  originalAmount: string;
  currency: MovementCurrency;
  exchangeRateCop?: string;
  periodId?: string;
  categoryId?: string;
}

export interface MovementResponse {
  id: string;
  type: MovementType;
  date: string | null;
  description: string;
  originalAmount: number;
  currency: MovementCurrency;
  exchangeRateCop: number | null;
  amountCop: number;
  periodId: string | null;
  fixedExpenseId: string | null;
  categoryId: string | null;
}

export type FixedExpenseIconName =
  | "REPEAT"
  | "HOME"
  | "SERVICES"
  | "INTERNET"
  | "PHONE"
  | "WORK"
  | "FOOD"
  | "TRANSPORT"
  | "ENTERTAINMENT"
  | "HEALTH"
  | "EDUCATION"
  | "SHOPPING"
  | "TRAVEL"
  | "GIFT"
  | "PET"
  | "SAVINGS"
  | "TAG"
  | "OTHER";

export interface FixedExpenseResponse {
  id: string;
  description: string;
  originalAmount: number;
  currency: MovementCurrency;
  categoryId: string | null;
  dueDay: number | null;
  icon: FixedExpenseIconName;
  sortOrder: number;
}

export interface CreateFixedExpenseRequest {
  description: string;
  originalAmount: string;
  currency: MovementCurrency;
  categoryId?: string;
  dueDay?: number | null;
  icon?: FixedExpenseIconName;
}

export interface ApplyFixedExpenseRequest {
  periodId: string;
  exchangeRateCop?: string;
}

export interface DebtResponse {
  id: string;
  description: string;
  originalAmount: number;
  currency: MovementCurrency;
  exchangeRateCop: number | null;
  amountCop: number;
}

export interface CreateDebtRequest {
  description: string;
  originalAmount: string;
  currency: MovementCurrency;
  exchangeRateCop?: string;
}

export type CategoryIconName =
  | "WORK"
  | "HOME"
  | "FOOD"
  | "TRANSPORT"
  | "ENTERTAINMENT"
  | "OTHER"
  | "HEALTH"
  | "EDUCATION"
  | "SHOPPING"
  | "SERVICES"
  | "PHONE"
  | "TRAVEL"
  | "GIFT"
  | "PET"
  | "SAVINGS"
  | "TAG";

export interface CategoryResponse {
  id: string;
  name: string;
  icon: CategoryIconName;
  movementCount: number;
  fixedExpenseCount: number;
}

export interface CategoryRequest {
  name: string;
  icon: CategoryIconName;
}

export interface PeriodResponse {
  id: string;
  startDate: string;
  endDate: string;
}

export interface CreatePeriodRequest {
  startDate: string;
}

export interface PlanResponse {
  periodId: string;
  startDate: string;
  endDate: string;
  incomeCop: number;
  expensesCop: number;
  balanceCop: number;
  movements: MovementResponse[];
}

export interface PairingSessionResponse {
  pairingToken: string;
  expiresAt: string;
  qrPayload: string;
}

export interface SyncDevice {
  deviceId: string;
  deviceName: string;
  connected: boolean;
  lastSeenAt: string | null;
  lastSyncAt: string | null;
  lastPulledSeq: number;
  pendingOutbox: number;
  appVersion: string | null;
}

export interface SyncStatusResponse {
  hostId: string;
  port: number;
  mdnsService: string;
  mdnsAdvertising: boolean;
  lanUrls: string[];
  devices: SyncDevice[];
}

interface ApiErrorBody {
  message?: string;
  details?: string[];
}

const UNREACHABLE = "No hay conexión con el backend. Comprueba que está en marcha.";

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(path, options).catch((cause: unknown) => {
    if (cause instanceof DOMException && cause.name === "AbortError") throw cause;
    throw new Error(UNREACHABLE);
  });

  if (!response.ok) {
    let message = `La API respondió ${response.status}`;

    try {
      const body = (await response.json()) as ApiErrorBody;
      if (body.message) message = body.message;
      if (body.details?.length) message += `: ${body.details.join("; ")}`;
    } catch {
      // El backend siempre responde JSON; un 5xx sin él viene del proxy, que no pudo contactarlo.
      if (response.status >= 500) message = UNREACHABLE;
    }

    throw new Error(message);
  }

  if (response.status === 204) return undefined as T;

  return (await response.json()) as T;
}

export function fetchHealth(signal?: AbortSignal): Promise<HealthResponse> {
  return request<HealthResponse>("/api/health", { signal });
}

export function fetchMovements(signal?: AbortSignal): Promise<MovementResponse[]> {
  return request<MovementResponse[]>("/api/movements", { signal });
}

export function createMovement(
  movement: CreateMovementRequest,
  signal?: AbortSignal,
): Promise<MovementResponse> {
  return request<MovementResponse>("/api/movements", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(movement),
    signal,
  });
}

export function updateMovement(
  id: string,
  movement: CreateMovementRequest,
  signal?: AbortSignal,
): Promise<MovementResponse> {
  return request<MovementResponse>(`/api/movements/${id}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(movement),
    signal,
  });
}

export function deleteMovement(id: string, signal?: AbortSignal): Promise<void> {
  return request<void>(`/api/movements/${id}`, { method: "DELETE", signal });
}

export function fetchPeriods(signal?: AbortSignal): Promise<PeriodResponse[]> {
  return request<PeriodResponse[]>("/api/periods", { signal });
}

export async function fetchInitialPeriod(signal?: AbortSignal): Promise<PeriodResponse | null> {
  const period = await request<PeriodResponse | undefined>("/api/periods/initial", { signal });
  return period ?? null;
}

export function createPeriod(
  period: CreatePeriodRequest,
  signal?: AbortSignal,
): Promise<PeriodResponse> {
  return request<PeriodResponse>("/api/periods", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(period),
    signal,
  });
}

export function fetchPlan(periodId: string, signal?: AbortSignal): Promise<PlanResponse> {
  return request<PlanResponse>(`/api/plan?periodId=${encodeURIComponent(periodId)}`, { signal });
}

export function fetchFixedExpenses(signal?: AbortSignal): Promise<FixedExpenseResponse[]> {
  return request<FixedExpenseResponse[]>("/api/fixed-expenses", { signal });
}

export function createFixedExpense(
  fixedExpense: CreateFixedExpenseRequest,
  signal?: AbortSignal,
): Promise<FixedExpenseResponse> {
  return request<FixedExpenseResponse>("/api/fixed-expenses", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(fixedExpense),
    signal,
  });
}

export function updateFixedExpense(
  id: string,
  fixedExpense: CreateFixedExpenseRequest,
  signal?: AbortSignal,
): Promise<FixedExpenseResponse> {
  return request<FixedExpenseResponse>(`/api/fixed-expenses/${id}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(fixedExpense),
    signal,
  });
}

export function deleteFixedExpense(id: string, signal?: AbortSignal): Promise<void> {
  return request<void>(`/api/fixed-expenses/${id}`, { method: "DELETE", signal });
}

export function reorderFixedExpenses(
  ids: string[],
  signal?: AbortSignal,
): Promise<FixedExpenseResponse[]> {
  return request<FixedExpenseResponse[]>("/api/fixed-expenses/order", {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ ids }),
    signal,
  });
}

export function applyFixedExpense(
  id: string,
  requestBody: ApplyFixedExpenseRequest,
  signal?: AbortSignal,
): Promise<MovementResponse> {
  return request<MovementResponse>(`/api/fixed-expenses/${id}/apply`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(requestBody),
    signal,
  });
}

export function fetchDebts(signal?: AbortSignal): Promise<DebtResponse[]> {
  return request<DebtResponse[]>("/api/debts", { signal });
}

export function createDebt(
  debt: CreateDebtRequest,
  signal?: AbortSignal,
): Promise<DebtResponse> {
  return request<DebtResponse>("/api/debts", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(debt),
    signal,
  });
}

export function updateDebt(
  id: string,
  debt: CreateDebtRequest,
  signal?: AbortSignal,
): Promise<DebtResponse> {
  return request<DebtResponse>(`/api/debts/${id}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(debt),
    signal,
  });
}

export function deleteDebt(id: string, signal?: AbortSignal): Promise<void> {
  return request<void>(`/api/debts/${id}`, { method: "DELETE", signal });
}

export function fetchCategories(signal?: AbortSignal): Promise<CategoryResponse[]> {
  return request<CategoryResponse[]>("/api/categories", { signal });
}

export function createCategory(
  category: CategoryRequest,
  signal?: AbortSignal,
): Promise<CategoryResponse> {
  return request<CategoryResponse>("/api/categories", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(category),
    signal,
  });
}

export function updateCategory(
  id: string,
  category: CategoryRequest,
  signal?: AbortSignal,
): Promise<CategoryResponse> {
  return request<CategoryResponse>(`/api/categories/${id}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(category),
    signal,
  });
}

export function deleteCategory(id: string, signal?: AbortSignal): Promise<void> {
  return request<void>(`/api/categories/${id}`, { method: "DELETE", signal });
}

export function createPairingSession(signal?: AbortSignal): Promise<PairingSessionResponse> {
  return request<PairingSessionResponse>("/api/sync/pairing-sessions", {
    method: "POST",
    signal,
  });
}

export function fetchSyncStatus(signal?: AbortSignal): Promise<SyncStatusResponse> {
  return request<SyncStatusResponse>("/api/sync/status", { signal });
}

export function revokeSyncDevice(deviceId: string, signal?: AbortSignal): Promise<void> {
  return request<void>(`/api/sync/devices/${encodeURIComponent(deviceId)}`, {
    method: "DELETE",
    signal,
  });
}
