import { Button, Input, toast } from "@brainid/share-ui";
import { useState } from "react";
import type { FormEvent, ReactNode } from "react";

import { i18n } from "../../../../i18n";
import { Modal } from "../../../../components/modal";

export type KeyDialogState =
  | { kind: "add" }
  | { initialTtl: number; key: string; kind: "ttl" }
  | { initialValue: string; key: string; kind: "value" }
  | { key: string; kind: "delete" }
  | { count: number; kind: "batch" };

interface KeyDialogsProps {
  dialog: KeyDialogState | null;
  onBatchDelete: () => Promise<void>;
  onClose: () => void;
  onCreate: (key: string, value: string, ttlSeconds: number | null) => Promise<void>;
  onDelete: (key: string) => Promise<void>;
  onUpdateTtl: (key: string, ttlSeconds: number) => Promise<void>;
  onUpdateValue: (key: string, value: string) => Promise<void>;
}

export function KeyDialogs({
  dialog,
  onBatchDelete,
  onClose,
  onCreate,
  onDelete,
  onUpdateTtl,
  onUpdateValue
}: Readonly<KeyDialogsProps>) {
  if (dialog === null) {
    return null;
  }
  switch (dialog.kind) {
    case "add":
      return (
        <Modal onClose={onClose} title={i18n.t("console.redisKeys.dialogs.addTitle")}>
          <AddKeyForm onClose={onClose} onCreate={onCreate} />
        </Modal>
      );
    case "value":
      return (
        <Modal onClose={onClose} title={i18n.t("console.redisKeys.dialogs.valueTitle")}>
          <EditValueForm
            initialValue={dialog.initialValue}
            targetKey={dialog.key}
            onClose={onClose}
            onUpdate={onUpdateValue}
          />
        </Modal>
      );
    case "ttl":
      return (
        <Modal onClose={onClose} title={i18n.t("console.redisKeys.dialogs.ttlTitle")}>
          <EditTtlForm
            initialTtl={dialog.initialTtl}
            targetKey={dialog.key}
            onClose={onClose}
            onUpdate={onUpdateTtl}
          />
        </Modal>
      );
    case "delete":
      return (
        <Modal onClose={onClose} title={i18n.t("console.redisKeys.dialogs.deleteTitle")}>
          <ConfirmBody
            message={i18n.t("console.redisKeys.dialogs.deleteMessage", { key: dialog.key })}
            onCancel={onClose}
            onConfirm={() => void onDelete(dialog.key)}
          />
        </Modal>
      );
    case "batch":
      return (
        <Modal onClose={onClose} title={i18n.t("console.redisKeys.dialogs.batchDeleteTitle")}>
          <ConfirmBody
            message={i18n.t("console.redisKeys.dialogs.batchDeleteMessage", { count: dialog.count })}
            onCancel={onClose}
            onConfirm={() => void onBatchDelete()}
          />
        </Modal>
      );
  }
}

function parseTtl(value: string): number | null {
  if (value.trim() === "") {
    return null;
  }
  const parsed = Number(value);
  if (!Number.isFinite(parsed) || !Number.isInteger(parsed) || parsed < -1) {
    return Number.NaN;
  }
  return parsed;
}

function AddKeyForm({
  onClose,
  onCreate
}: Readonly<{
  onClose: () => void;
  onCreate: (key: string, value: string, ttlSeconds: number | null) => Promise<void>;
}>) {
  const [key, setKey] = useState("");
  const [value, setValue] = useState("");
  const [ttl, setTtl] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const ttlSeconds = parseTtl(ttl);
    if (key.trim() === "") {
      toast.error(i18n.t("console.redisKeys.dialogs.keyRequired"));
      return;
    }
    if (ttlSeconds !== null && Number.isNaN(ttlSeconds)) {
      toast.error(i18n.t("console.redisKeys.dialogs.ttlInvalid"));
      return;
    }
    setBusy(true);
    try {
      await onCreate(key.trim(), value, ttlSeconds);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="flex flex-col gap-3" onSubmit={submit}>
      <Field label={i18n.t("console.redisKeys.dialogs.keyLabel")}>
        <Input
          autoFocus
          className="font-mono"
          placeholder={i18n.t("console.redisKeys.dialogs.keyPlaceholder")}
          value={key}
          onChange={(event) => setKey(event.target.value)}
        />
      </Field>
      <Field label={i18n.t("console.redisKeys.dialogs.valueLabel")}>
        <textarea
          className="min-h-24 w-full rounded-lg border border-border bg-transparent px-3 py-2 font-mono text-xs outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
          placeholder={i18n.t("console.redisKeys.dialogs.valuePlaceholder")}
          value={value}
          onChange={(event) => setValue(event.target.value)}
        />
      </Field>
      <Field label={i18n.t("console.redisKeys.dialogs.ttlLabel")}>
        <Input
          inputMode="numeric"
          placeholder={i18n.t("console.redisKeys.dialogs.ttlPlaceholder")}
          value={ttl}
          onChange={(event) => setTtl(event.target.value)}
        />
      </Field>
      <div className="mt-2 flex justify-end gap-2">
        <Button size="sm" type="button" variant="outline" onClick={onClose}>
          {i18n.t("console.redisKeys.dialogs.cancel")}
        </Button>
        <Button disabled={busy} size="sm" type="submit">
          {i18n.t("console.redisKeys.dialogs.confirm")}
        </Button>
      </div>
    </form>
  );
}

function EditValueForm({
  initialValue,
  onClose,
  onUpdate,
  targetKey
}: Readonly<{
  initialValue: string;
  onClose: () => void;
  onUpdate: (key: string, value: string) => Promise<void>;
  targetKey: string;
}>) {
  const [value, setValue] = useState(initialValue);
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    try {
      await onUpdate(targetKey, value);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="flex flex-col gap-3" onSubmit={submit}>
      <Field label={i18n.t("console.redisKeys.dialogs.keyLabel")}>
        <p className="truncate font-mono text-xs text-muted-foreground">{targetKey}</p>
      </Field>
      <Field label={i18n.t("console.redisKeys.dialogs.valueLabel")}>
        <textarea
          autoFocus
          className="min-h-28 w-full rounded-lg border border-border bg-transparent px-3 py-2 font-mono text-xs outline-none focus-visible:ring-3 focus-visible:ring-ring/50"
          value={value}
          onChange={(event) => setValue(event.target.value)}
        />
      </Field>
      <div className="mt-2 flex justify-end gap-2">
        <Button size="sm" type="button" variant="outline" onClick={onClose}>
          {i18n.t("console.redisKeys.dialogs.cancel")}
        </Button>
        <Button disabled={busy} size="sm" type="submit">
          {i18n.t("console.redisKeys.dialogs.confirm")}
        </Button>
      </div>
    </form>
  );
}

function EditTtlForm({
  initialTtl,
  onClose,
  onUpdate,
  targetKey
}: Readonly<{
  initialTtl: number;
  onClose: () => void;
  onUpdate: (key: string, ttlSeconds: number) => Promise<void>;
  targetKey: string;
}>) {
  const [ttl, setTtl] = useState(initialTtl > 0 ? String(initialTtl) : "");
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const parsed = parseTtl(ttl);
    if (parsed === null) {
      await onUpdate(targetKey, -1);
      return;
    }
    if (Number.isNaN(parsed)) {
      toast.error(i18n.t("console.redisKeys.dialogs.ttlInvalid"));
      return;
    }
    setBusy(true);
    try {
      await onUpdate(targetKey, parsed);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="flex flex-col gap-3" onSubmit={submit}>
      <Field label={i18n.t("console.redisKeys.dialogs.keyLabel")}>
        <p className="truncate font-mono text-xs text-muted-foreground">{targetKey}</p>
      </Field>
      <Field label={i18n.t("console.redisKeys.dialogs.ttlLabel")}>
        <Input
          autoFocus
          inputMode="numeric"
          placeholder={i18n.t("console.redisKeys.dialogs.ttlPlaceholder")}
          value={ttl}
          onChange={(event) => setTtl(event.target.value)}
        />
      </Field>
      <div className="mt-2 flex justify-end gap-2">
        <Button size="sm" type="button" variant="outline" onClick={onClose}>
          {i18n.t("console.redisKeys.dialogs.cancel")}
        </Button>
        <Button disabled={busy} size="sm" type="submit">
          {i18n.t("console.redisKeys.dialogs.confirm")}
        </Button>
      </div>
    </form>
  );
}

function ConfirmBody({
  message,
  onCancel,
  onConfirm
}: Readonly<{ message: string; onCancel: () => void; onConfirm: () => void }>) {
  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm leading-6 text-muted-foreground">{message}</p>
      <div className="flex justify-end gap-2">
        <Button size="sm" type="button" variant="outline" onClick={onCancel}>
          {i18n.t("console.redisKeys.dialogs.cancel")}
        </Button>
        <Button size="sm" type="button" variant="destructive" onClick={onConfirm}>
          {i18n.t("console.redisKeys.dialogs.confirm")}
        </Button>
      </div>
    </div>
  );
}

function Field({ children, label }: Readonly<{ children: ReactNode; label: string }>) {
  return (
    <label className="flex flex-col gap-1.5 text-sm">
      <span className="text-xs text-muted-foreground">{label}</span>
      {children}
    </label>
  );
}