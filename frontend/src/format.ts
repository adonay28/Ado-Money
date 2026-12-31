import type { MovementCurrency } from "./api";

const moneyFormatter = new Intl.NumberFormat("es-CO", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const originalFormatter = new Intl.NumberFormat("es-CO", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 12,
});

const decimalFormatter = new Intl.NumberFormat("es-CO", {
  maximumFractionDigits: 12,
});

const percentFormatter = new Intl.NumberFormat("es-CO", {
  maximumFractionDigits: 1,
});

export function formatCop(value: number): string {
  return `${value < 0 ? "-" : ""}$${moneyFormatter.format(Math.abs(value))}`;
}

/** Importe en su moneda original, sin recortar los decimales capturados. */
export function formatOriginal(value: number, currency: MovementCurrency): string {
  const amount = originalFormatter.format(value);
  return currency === "COP" ? `$${amount}` : `${amount} ${currency}`;
}

export function formatRate(rate: number, currency: MovementCurrency): string {
  return `${decimalFormatter.format(rate)} COP/${currency}`;
}

export function formatPercent(value: number): string {
  return `${percentFormatter.format(value)} %`;
}

/** Valor de la API escrito como lo espera un campo de importe: «1.234,5». */
export function toAmountInput(value: number | null | undefined): string {
  return value === null || value === undefined ? "" : decimalFormatter.format(value);
}

const SINGLE_THOUSANDS_GROUP = /^[1-9]\d{0,2}\.\d{3}$/;

export function parseAmountInput(text: string): string {
  let cleaned = text.replace(/[^\d.,]/g, "");
  const dotCount = (cleaned.match(/\./g) ?? []).length;

  // «850.000» son miles, pero «4000.55» y «0.125» se siguen aceptando como decimales.
  if (cleaned.includes(",") || dotCount > 1 || SINGLE_THOUSANDS_GROUP.test(cleaned)) {
    cleaned = cleaned.replace(/\./g, "").replace(/,/g, ".");
  }

  const parts = cleaned.split(".");
  cleaned = parts[0] + (parts.length > 1 ? `.${parts.slice(1).join("")}` : "");
  if (cleaned.startsWith(".")) cleaned = `0${cleaned}`;

  return cleaned;
}
