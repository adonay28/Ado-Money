import { useEffect, useId, useRef, type ReactNode } from "react";
import { CloseIcon } from "./icons";

export type ModalTone = "income" | "expense" | "danger";

interface ModalProps {
  title: string;
  description?: string;
  icon: ReactNode;
  tone?: ModalTone;
  size?: "small" | "regular";
  /** Mientras hay una petición en curso no se puede cerrar el popup. */
  busy?: boolean;
  onClose: () => void;
  children: ReactNode;
}

/**
 * Popup sobre `<dialog>` nativo: el navegador retiene el foco dentro y deja inerte el resto.
 * El control marcado con `data-autofocus` recibe el foco al abrir.
 */
export default function Modal({
  title,
  description,
  icon,
  tone = "income",
  size = "regular",
  busy = false,
  onClose,
  children,
}: ModalProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();
  const descriptionId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;

    const opener = document.activeElement;
    dialog.showModal();
    dialog.querySelector<HTMLElement>("[data-autofocus]")?.focus();

    return () => {
      dialog.close();
      // Si quien abrió el popup ya no existe (fila eliminada), el foco vuelve al contenido.
      const target =
        opener instanceof HTMLElement && opener.isConnected && opener !== document.body
          ? opener
          : document.getElementById("contenido");
      target?.focus();
    };
  }, []);

  function requestClose(): void {
    if (!busy) onClose();
  }

  return (
    <dialog
      ref={ref}
      className={`modal modal-${size} tone-${tone}`}
      aria-labelledby={titleId}
      aria-describedby={description ? descriptionId : undefined}
      onCancel={(event) => {
        event.preventDefault();
        requestClose();
      }}
      onKeyDown={(event) => {
        if (event.key !== "Escape") return;
        event.preventDefault();
        requestClose();
      }}
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) requestClose();
      }}
    >
      <div className="modal-content">
        <header className="modal-header">
          <span className="modal-icon">{icon}</span>
          <div className="modal-heading">
            <h2 id={titleId}>{title}</h2>
            {description && <p id={descriptionId}>{description}</p>}
          </div>
          <button
            className="icon-button"
            type="button"
            aria-label="Cerrar"
            onClick={requestClose}
            disabled={busy}
          >
            <CloseIcon />
          </button>
        </header>
        {children}
      </div>
    </dialog>
  );
}

interface ModalActionsProps {
  submitLabel: string;
  busyLabel: string;
  busy: boolean;
  tone?: ModalTone;
  onCancel: () => void;
}

export function ModalActions({
  submitLabel,
  busyLabel,
  busy,
  tone = "income",
  onCancel,
}: ModalActionsProps) {
  return (
    <div className="modal-actions">
      <button className="button secondary" type="button" onClick={onCancel} disabled={busy}>
        Cancelar
      </button>
      <button className={`button ${tone}`} type="submit" disabled={busy}>
        {busy ? busyLabel : submitLabel}
      </button>
    </div>
  );
}
