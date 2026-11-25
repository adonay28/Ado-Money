interface ToastProps {
  message: string;
  onClose: () => void;
}

export default function Toast({ message, onClose }: ToastProps) {
  return (
    <div className="toast" role="status" aria-live="polite">
      <span className="toast-dot" aria-hidden="true" />
      <span>{message}</span>
      <button className="toast-close" type="button" aria-label="Cerrar notificación" onClick={onClose}>
        ×
      </button>
    </div>
  );
}
