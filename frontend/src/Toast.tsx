import { CheckIcon, CloseIcon } from "./ui/icons";

interface ToastProps {
  message: string;
  onClose: () => void;
}

/** La región viva permanece montada para que los lectores de pantalla anuncien cada aviso. */
export default function Toast({ message, onClose }: ToastProps) {
  return (
    <div className="toast-region" role="status">
      {message && (
        <div className="toast">
          <CheckIcon />
          <span>{message}</span>
          <button
            className="icon-button ghost"
            type="button"
            aria-label="Cerrar notificación"
            onClick={onClose}
          >
            <CloseIcon />
          </button>
        </div>
      )}
    </div>
  );
}
