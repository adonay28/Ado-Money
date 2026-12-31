import { Fragment, useEffect, useRef, useState } from "react";
import type { PeriodResponse } from "../api";
import { ChevronLeftIcon, ChevronRightIcon, PlusIcon } from "../ui/icons";
import CreatePeriodDialog from "./CreatePeriodDialog";
import { formatPeriodRange, formatPeriodRangeWithYear, periodYear } from "./periodFormat";

interface PeriodStripProps {
  periods: PeriodResponse[];
  selectedId: number | null;
  onSelect: (periodId: number) => void;
  onCreated: (period: PeriodResponse) => void;
  onNotify: (message: string) => void;
}

export default function PeriodStrip({
  periods,
  selectedId,
  onSelect,
  onCreated,
  onNotify,
}: PeriodStripProps) {
  const [creating, setCreating] = useState(false);
  const stripRef = useRef<HTMLDivElement>(null);
  const selectedIndex = periods.findIndex((period) => period.id === selectedId);
  const previous = periods[selectedIndex - 1];
  const next = selectedIndex >= 0 ? periods[selectedIndex + 1] : undefined;

  useEffect(() => {
    const strip = stripRef.current;
    const chip = strip?.querySelector<HTMLElement>("[aria-current]");
    if (!strip || !chip) return;
    strip.scrollTo({
      left: chip.offsetLeft - (strip.clientWidth - chip.offsetWidth) / 2,
      behavior: "smooth",
    });
  }, [selectedId, periods]);

  return (
    <nav className="period-nav" aria-label="Quincenas">
      <button
        className="icon-button"
        type="button"
        aria-label="Quincena anterior"
        disabled={!previous}
        onClick={() => previous && onSelect(previous.id)}
      >
        <ChevronLeftIcon />
      </button>

      <div className="period-strip" ref={stripRef}>
        {periods.map((period, index) => {
          const year = periodYear(period.startDate);
          const startsYear = index === 0 || year !== periodYear(periods[index - 1].startDate);

          return (
            <Fragment key={period.id}>
              {startsYear && <span className="period-year">{year}</span>}
              <button
                type="button"
                className="period-chip"
                aria-current={period.id === selectedId ? "true" : undefined}
                title={formatPeriodRangeWithYear(period)}
                onClick={() => onSelect(period.id)}
              >
                {formatPeriodRange(period)}
              </button>
            </Fragment>
          );
        })}
      </div>

      <button
        className="icon-button"
        type="button"
        aria-label="Quincena siguiente"
        disabled={!next}
        onClick={() => next && onSelect(next.id)}
      >
        <ChevronRightIcon />
      </button>

      <button
        className="button secondary new-period"
        type="button"
        aria-label="Nueva quincena"
        onClick={() => setCreating(true)}
      >
        <PlusIcon />
        <span className="new-period-label">Nueva quincena</span>
      </button>

      {creating && (
        <CreatePeriodDialog
          periods={periods}
          onClose={() => setCreating(false)}
          onCreated={(period) => {
            onCreated(period);
            onNotify("Quincena creada correctamente");
          }}
        />
      )}
    </nav>
  );
}
