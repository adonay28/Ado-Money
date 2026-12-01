const shortDate = new Intl.DateTimeFormat("es-CO", {
  day: "numeric",
  month: "short",
});

function parseDate(value: string): Date {
  return new Date(`${value}T12:00:00`);
}

export function formatPeriodRange(startDate: string, endDate: string): string {
  return `${shortDate.format(parseDate(startDate))} – ${shortDate.format(parseDate(endDate))}`;
}

export function formatPeriodYear(startDate: string): string {
  return startDate.slice(0, 4);
}
