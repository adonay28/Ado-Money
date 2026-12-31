import { useEffect, useId, useRef, useState, type KeyboardEvent, type ReactNode } from "react";
import { MoreIcon } from "./icons";

export interface ActionMenuItem {
  label: string;
  icon: ReactNode;
  danger?: boolean;
  onSelect: () => void;
}

interface ActionMenuProps {
  label: string;
  items: ActionMenuItem[];
  disabled?: boolean;
}

const GAP = 6;

/** Menú «⋮» en la capa superior (Popover API), para que no lo recorte el contenedor de la tabla. */
export default function ActionMenu({ label, items, disabled = false }: ActionMenuProps) {
  const buttonRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLDivElement>(null);
  const menuId = useId();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const button = buttonRef.current;
    const menu = menuRef.current;
    if (!open || !button || !menu) return;

    const anchor = button.getBoundingClientRect();
    const fitsBelow = anchor.bottom + GAP + menu.offsetHeight <= window.innerHeight;
    menu.style.top = `${fitsBelow ? anchor.bottom + GAP : anchor.top - GAP - menu.offsetHeight}px`;
    menu.style.left = `${Math.max(GAP, anchor.right - menu.offsetWidth)}px`;
    menu.querySelector<HTMLElement>("[role=menuitem]")?.focus({ preventScroll: true });

    const close = () => menu.hidePopover();
    window.addEventListener("scroll", close, true);
    window.addEventListener("resize", close);
    return () => {
      window.removeEventListener("scroll", close, true);
      window.removeEventListener("resize", close);
    };
  }, [open]);

  function handleKeyDown(event: KeyboardEvent<HTMLDivElement>): void {
    const options = [...event.currentTarget.querySelectorAll<HTMLElement>("[role=menuitem]")];
    const current = options.indexOf(document.activeElement as HTMLElement);
    const targets: Record<string, number> = {
      ArrowDown: (current + 1) % options.length,
      ArrowUp: (current - 1 + options.length) % options.length,
      Home: 0,
      End: options.length - 1,
    };

    if (event.key in targets) {
      event.preventDefault();
      options[targets[event.key]].focus();
    } else if (event.key === "Tab") {
      menuRef.current?.hidePopover();
    }
  }

  return (
    <>
      <button
        ref={buttonRef}
        className="icon-button ghost"
        type="button"
        aria-label={label}
        aria-haspopup="menu"
        aria-expanded={open}
        disabled={disabled}
        popoverTarget={menuId}
      >
        <MoreIcon />
      </button>
      <div
        ref={menuRef}
        id={menuId}
        className="action-menu"
        role="menu"
        aria-label={label}
        popover="auto"
        onToggle={(event) => setOpen(event.newState === "open")}
        onKeyDown={handleKeyDown}
      >
        {items.map((item) => (
          <button
            key={item.label}
            type="button"
            role="menuitem"
            tabIndex={-1}
            className={item.danger ? "danger" : undefined}
            onClick={() => {
              menuRef.current?.hidePopover();
              // El popup que se abra después devolverá el foco a este botón al cerrarse.
              buttonRef.current?.focus();
              item.onSelect();
            }}
          >
            {item.icon}
            {item.label}
          </button>
        ))}
      </div>
    </>
  );
}
