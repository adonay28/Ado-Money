import type { PeriodResponse } from "../api";

type DateRange = Pick<PeriodResponse, "startDate" | "endDate">;

// «es-CO» escribe «25 de dic»; «es» da la forma corta «25 dic».
const shortDate = new Intl.DateTimeFormat("es", { day: "numeric", month: "short" });
const fullDate = new Intl.DateTimeFormat("es", { day: "numeric", month: "short", year: "numeric" });

function parseDate(value: string): Date {
  return new Date(`${value}T12:00:00`);
}

export function formatDate(value: string): string {
  return fullDate.format(parseDate(value));
}

export function formatPeriodRange({ startDate, endDate }: DateRange): string {
  return `${shortDate.format(parseDate(startDate))} – ${shortDate.format(parseDate(endDate))}`;
}

export function formatPeriodRangeWithYear({ startDate, endDate }: DateRange): string {
  const start = periodYear(startDate) === periodYear(endDate) ? shortDate : fullDate;
  return `${start.format(parseDate(startDate))} – ${formatDate(endDate)}`;
}

export function periodYear(date: string): string {
  return date.slice(0, 4);
}

export function dayAfter(date: string): string {
  const next = new Date(`${date}T12:00:00Z`);
  next.setUTCDate(next.getUTCDate() + 1);
  return next.toISOString().slice(0, 10);
}
