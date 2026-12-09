import type { ApplicationNode } from "@brainid/api-client";
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input
} from "@brainid/share-ui";
import { useState } from "react";

import { i18n } from "../../../../i18n";

export function LinkEditorDialog({
  currentApplicationId,
  linkedIds,
  onConfirm,
  onOpenChange,
  options
}: Readonly<{
  currentApplicationId: string;
  linkedIds: string[];
  onConfirm: (ids: string[]) => void;
  onOpenChange: (open: boolean) => void;
  options: ApplicationNode[];
}>) {
  const [checked, setChecked] = useState<Set<string>>(() => new Set(linkedIds));
  const [needle, setNeedle] = useState("");

  const candidates = options.filter((option) => option.id !== currentApplicationId);
  const filtered = candidates.filter((option) => {
    const value = needle.trim().toLowerCase();
    if (value === "") {
      return true;
    }
    return option.name.toLowerCase().includes(value)
      || option.clientId.toLowerCase().includes(value);
  });

  function toggle(id: string, isChecked: boolean) {
    setChecked((previous) => {
      const next = new Set(previous);
      if (isChecked) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }

  return (
    <Dialog open onOpenChange={onOpenChange}>
      <DialogContent className="sm:max-w-xl">
        <DialogHeader>
          <DialogTitle>{i18n.t("console.applicationRelationships.picker.title")}</DialogTitle>
        </DialogHeader>
        <Input
          placeholder={i18n.t("console.applicationRelationships.picker.searchPlaceholder")}
          value={needle}
          onChange={(event) => setNeedle(event.target.value)}
        />
        <div
          className={
            "flex max-h-80 flex-col gap-1 overflow-y-auto rounded-lg border border-border p-2"
          }
        >
          {filtered.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              {i18n.t("console.applicationRelationships.picker.empty")}
            </p>
          ) : (
            filtered.map((option) => (
              <label
                className="flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-sm hover:bg-muted/60"
                key={option.id}
              >
                <Checkbox
                  checked={checked.has(option.id)}
                  onCheckedChange={(value) => toggle(option.id, value === true)}
                />
                <span className="min-w-0 flex-1 truncate">{option.name}</span>
                <span className="max-w-[45%] truncate text-xs text-muted-foreground">
                  {option.clientId}
                </span>
              </label>
            ))
          )}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.applicationRelationships.picker.cancel")}
          </Button>
          <Button type="button" onClick={() => onConfirm([...checked])}>
            {i18n.t("console.applicationRelationships.picker.confirm")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}