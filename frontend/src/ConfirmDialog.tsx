import { TrashIcon } from "./ui/icons";
import Modal, { ModalActions } from "./ui/Modal";

interface ConfirmDialogProps {
  title: string;
  message: string;
  busy?: boolean;
  error?: string;
  onCancel: () => void;
  onConfirm: () => void;
}

export default function ConfirmDialog({
  title,
  message,
  busy = false,
  error = "",
  onCancel,
  onConfirm,
}: ConfirmDialogProps) {
  return (
    <Modal
      title={title}
      description={message}
      icon={<TrashIcon />}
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
          submitLabel="Eliminar"
          busyLabel="Eliminando…"
          busy={busy}
          tone="danger"
          onCancel={onCancel}
        />
      </form>
    </Modal>
  );
}
