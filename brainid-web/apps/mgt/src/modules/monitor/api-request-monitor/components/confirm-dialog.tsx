import { Button } from "@brainid/share-ui";

import { Modal } from "../../../../components/modal";
import { i18n } from "../../../../i18n";

interface ConfirmDialogProps {
  busy: boolean;
  message: string;
  onCancel: () => void;
  onConfirm: () => void;
  title: string;
}

export function ConfirmDialog({
  busy,
  message,
  onCancel,
  onConfirm,
  title
}: Readonly<ConfirmDialogProps>) {
  return (
    <Modal title={title} onClose={onCancel}>
      <p className="text-sm text-muted-foreground">{message}</p>
      <div className="mt-5 flex items-center justify-end gap-2">
        <Button disabled={busy} size="sm" type="button" variant="outline" onClick={onCancel}>
          {i18n.t("console.apiRequestMonitor.confirm.cancel")}
        </Button>
        <Button disabled={busy} size="sm" type="button" variant="destructive" onClick={onConfirm}>
          {i18n.t("console.apiRequestMonitor.confirm.confirm")}
        </Button>
      </div>
    </Modal>
  );
}