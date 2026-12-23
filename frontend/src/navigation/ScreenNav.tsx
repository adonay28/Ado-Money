export type Screen = "planificacion" | "deudas" | "sincronizacion";

interface ScreenNavProps {
  active: Screen;
  onSelect: (screen: Screen) => void;
}

const screens: { id: Screen; label: string }[] = [
  { id: "planificacion", label: "Planificación" },
  { id: "deudas", label: "Deudas" },
  { id: "sincronizacion", label: "Sincronización" },
];

export default function ScreenNav({ active, onSelect }: ScreenNavProps) {
  return (
    <nav className="screen-nav" aria-label="Secciones de la app">
      {screens.map((screen) => (
        <button
          key={screen.id}
          type="button"
          className={`screen-tab${active === screen.id ? " selected" : ""}`}
          aria-current={active === screen.id ? "page" : undefined}
          onClick={() => onSelect(screen.id)}
        >
          {screen.label}
        </button>
      ))}
    </nav>
  );
}
