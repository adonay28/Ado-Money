const copFormatter = new Intl.NumberFormat("es-CO", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const decimalFormatter = new Intl.NumberFormat("es-CO", {
  maximumFractionDigits: 12,
});

export function formatCop(value: number): string {
  return copFormatter.format(value);
}

export function formatDecimal(value: number): string {
  return decimalFormatter.format(value);
}

export function truncate(text: string, maxLength: number): string {
  return text.length > maxLength ? `${text.slice(0, maxLength)}...` : text;
}

export function parseAmountInput(text: string): string {
  const hasComma = text.includes(",");
  const dotCount = (text.match(/\./g) ?? []).length;
  let cleaned = text.replace(/[^\d.,]/g, "");

  if (hasComma || dotCount > 1) {
    cleaned = cleaned.replace(/\./g, "").replace(/,/g, ".");
  }

  const parts = cleaned.split(".");
  cleaned = parts[0] + (parts.length > 1 ? `.${parts.slice(1).join("")}` : "");
  if (cleaned.startsWith(".")) cleaned = `0${cleaned}`;

  return cleaned;
}

export function formatAmountInput(raw: string): string {
  if (!raw) return "";

  const parts = raw.split(".");
  const integer = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ".");

  return parts.length > 1 ? `${integer},${parts[1]}` : integer;
}
