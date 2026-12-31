import type { ReactNode } from "react";
import { TrashIcon } from "./ui/icons";
import Modal, { ModalActions } from "./ui/Modal";

interface ConfirmDialogProps {
  title: string;
  message: string;
  confirmLabel?: string;
  busyLabel?: string;
  icon?: ReactNode;
  busy?: boolean;
  error?: string;
  onCancel: () => void;
  onConfirm: () => void;
}

export default function ConfirmDialog({
  title,
  message,
  confirmLabel = "Eliminar",
  busyLabel = "Eliminando…",
  icon = <TrashIcon />,
  busy = false,
  error = "",
  onCancel,
  onConfirm,
}: ConfirmDialogProps) {
  return (
    <Modal
      title={title}
      description={message}
      icon={icon}
      tone="danger"
      size="small"
      busy={busy}
      onClose={onCancel}
    >
      <form
        onSubmit={(event) => {
          event.preventDefault();
          onConfirm();
        }}
      >
        {error && <p className="form-error" role="alert">{error}</p>}
        <ModalActions
          submitLabel={confirmLabel}
          busyLabel={busyLabel}
          busy={busy}
          tone="danger"
          onCancel={onCancel}
        />
      </form>
    </Modal>
  );
}
