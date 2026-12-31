import { useId } from "react";
import type { MovementCurrency } from "../api";
import { formatOriginal, parseAmountInput } from "../format";
import SegmentedControl from "./SegmentedControl";

export interface MoneyValue {
  amount: string;
  currency: MovementCurrency;
  rate: string;
}

interface MoneyFieldsProps {
  value: MoneyValue;
  onChange: (value: MoneyValue) => void;
  /** Los gastos fijos no guardan tasa: se pide al asignarlos a una quincena. */
  withRate?: boolean;
  autoFocus?: boolean;
}

const currencies: { value: MovementCurrency; label: string }[] = [
  { value: "COP", label: "COP" },
  { value: "USD", label: "USD" },
  { value: "EUR", label: "EUR" },
];

export default function MoneyFields({
  value,
  onChange,
  withRate = true,
  autoFocus = false,
}: MoneyFieldsProps) {
  const id = useId();
  const foreign = value.currency !== "COP";

  return (
    <>
      <div className="field">
        <label htmlFor={`${id}-amount`}>Importe original</label>
        <input
          id={`${id}-amount`}
          type="text"
          inputMode="decimal"
          autoComplete="off"
          required
          placeholder="0"
          data-autofocus={autoFocus || undefined}
          aria-describedby={`${id}-amount-hint`}
          value={value.amount}
          onChange={(event) => onChange({ ...value, amount: event.target.value })}
        />
        <p className="field-hint" id={`${id}-amount-hint`}>
          Miles con punto y decimales con coma.
        </p>
      </div>

      <SegmentedControl
        legend="Moneda"
        options={currencies}
        value={value.currency}
        onChange={(currency) => onChange({ ...value, currency })}
      />

      {foreign && withRate && (
        <RateField
          currency={value.currency}
          rate={value.rate}
          hint="Se guarda con este registro; no se consulta una tasa externa."
          onChange={(rate) => onChange({ ...value, rate })}
        />
      )}

      <MoneyPreview value={value} withRate={withRate} />
    </>
  );
}

interface RateFieldProps {
  currency: MovementCurrency;
  rate: string;
  hint: string;
  autoFocus?: boolean;
  onChange: (rate: string) => void;
}

export function RateField({ currency, rate, hint, autoFocus = false, onChange }: RateFieldProps) {
  const id = useId();

  return (
    <div className="field field-full">
      <label htmlFor={id}>Tasa COP por {currency}</label>
      <input
        id={id}
        type="text"
        inputMode="decimal"
        autoComplete="off"
        required
        placeholder="Ej. 4.000,55"
        data-autofocus={autoFocus || undefined}
        aria-describedby={`${id}-hint`}
        value={rate}
        onChange={(event) => onChange(event.target.value)}
      />
      <p className="field-hint" id={`${id}-hint`}>
        {hint}
      </p>
    </div>
  );
}

interface MoneyPreviewProps {
  value: MoneyValue;
  withRate?: boolean;
}

/** Muestra cómo se interpretó lo escrito; el equivalente definitivo lo calcula el backend. */
export function MoneyPreview({ value, withRate = true }: MoneyPreviewProps) {
  const amount = Number(parseAmountInput(value.amount));
  if (!amount) return null;

  const original = formatOriginal(amount, value.currency);

  if (value.currency === "COP") {
    return (
      <p className="money-preview">
        <span>Importe</span>
        <strong>{original}</strong>
      </p>
    );
  }

  if (!withRate) {
    return (
      <p className="money-preview">
        <span>La tasa se pedirá al asignarlo</span>
        <strong>{original}</strong>
      </p>
    );
  }

  const rate = Number(parseAmountInput(value.rate));

  return (
    <p className="money-preview">
      <span>
        {original}
        {rate > 0 && ` × ${formatOriginal(rate, "COP")}`}
      </span>
      <strong>{rate > 0 ? `≈ ${formatOriginal(amount * rate, "COP")}` : "Falta la tasa"}</strong>
    </p>
  );
}
