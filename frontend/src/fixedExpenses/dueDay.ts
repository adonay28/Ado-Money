/** Día mostrado: si el mes no tiene el día guardado, es el último día de ese mes. */
export function displayedDueDay(dueDay: number, year: number, monthIndex: number): number {
  const lastDay = new Date(year, monthIndex + 1, 0).getDate();
  return Math.min(dueDay, lastDay);
}

export function formatDueDay(dueDay: number | null, now = new Date()): string | null {
  if (dueDay === null) return null;
  const displayed = displayedDueDay(dueDay, now.getFullYear(), now.getMonth());
  return `Vence el ${displayed}`;
}

/** Devuelve el día, null si está vacío, o un mensaje si no es un entero de 1 a 31. */
export function parseDueDayInput(value: string): number | null | string {
  const trimmed = value.trim();
  if (trimmed === "") return null;
  if (!/^[0-9]+$/.test(trimmed)) {
    return "El día de vencimiento debe ser un entero de 1 a 31";
  }
  const day = Number(trimmed);
  if (day < 1 || day > 31) {
    return "El día de vencimiento debe ser un entero de 1 a 31";
  }
  return day;
}
