import { useEffect, useRef, useState } from "react";
import SyncIndicator from "../sync/SyncIndicator";
import type { SyncState } from "../sync/useSyncStatus";
import { CalendarIcon, CardIcon, CloseIcon, Logo, MenuIcon, SyncIcon, TagIcon } from "../ui/icons";

export type Screen = "planificacion" | "deudas" | "categorias" | "sincronizacion";
export type BackendStatus = "pending" | "ok" | "error";

interface AppHeaderProps {
  active: Screen;
  status: BackendStatus;
  sync: SyncState;
  onSelect: (screen: Screen) => void;
}

const screens = [
  { id: "planificacion", label: "Planificación", icon: <CalendarIcon /> },
  { id: "deudas", label: "Deudas", icon: <CardIcon /> },
  { id: "categorias", label: "Categorías", icon: <TagIcon /> },
  { id: "sincronizacion", label: "Sincronización", icon: <SyncIcon /> },
] as const;

const statusLabels: Record<BackendStatus, string> = {
  pending: "Conectando…",
  ok: "Conectado",
  error: "Sin conexión",
};

export default function AppHeader({ active, status, sync, onSelect }: AppHeaderProps) {
  const [menuOpen, setMenuOpen] = useState(false);
  const headerRef = useRef<HTMLElement>(null);
  const toggleRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!menuOpen) return;

    function handlePointer(event: PointerEvent): void {
      if (!headerRef.current?.contains(event.target as Node)) setMenuOpen(false);
    }

    function handleKey(event: KeyboardEvent): void {
      if (event.key !== "Escape") return;
      setMenuOpen(false);
      toggleRef.current?.focus();
    }

    document.addEventListener("pointerdown", handlePointer);
    document.addEventListener("keydown", handleKey);
    return () => {
      document.removeEventListener("pointerdown", handlePointer);
      document.removeEventListener("keydown", handleKey);
    };
  }, [menuOpen]);

  return (
    <header className="app-header" ref={headerRef}>
      <button
        ref={toggleRef}
        className="icon-button ghost menu-toggle"
        type="button"
        aria-label={menuOpen ? "Cerrar menú" : "Abrir menú"}
        aria-expanded={menuOpen}
        aria-controls="menu-principal"
        onClick={() => setMenuOpen((open) => !open)}
      >
        {menuOpen ? <CloseIcon /> : <MenuIcon />}
      </button>

      <div className="brand">
        <Logo />
        <div>
          <h1>Ado-Money</h1>
          <p>Finanzas personales por quincenas</p>
        </div>
      </div>

      <nav
        id="menu-principal"
        className={`main-nav${menuOpen ? " open" : ""}`}
        aria-label="Secciones de la app"
      >
        {screens.map((screen) => (
          <button
            key={screen.id}
            type="button"
            aria-current={active === screen.id ? "page" : undefined}
            onClick={() => {
              onSelect(screen.id);
              setMenuOpen(false);
            }}
          >
            {screen.icon}
            {screen.label}
          </button>
        ))}
      </nav>

      <SyncIndicator sync={sync} />

      <p className={`backend-status ${status}`} role="status" title="Estado del backend">
        <span className="status-dot" aria-hidden="true" />
        <span className="status-text">
          <span className="sr-only">Backend: </span>
          {statusLabels[status]}
        </span>
      </p>
    </header>
  );
}
