import type { OrganizationNode } from "@brainid/api-client";
import {
  Button,
  Checkbox,
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  Input,
  toast
} from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { i18n } from "../../../../i18n";
import { organizationsApi } from "../../../../lib/organizations";
import { usersApi } from "../../../../lib/users";
import { groupsApi } from "../../../../lib/user-groups";

export type AccessType = "organizations" | "users" | "groups";

interface AccessOption {
  id: string;
  name: string;
  secondary: string | null;
}

function flattenOrganizations(nodes: OrganizationNode[], parents: string[]): AccessOption[] {
  return nodes.flatMap((node) => {
    const path = [...parents, node.name];
    return [
      { id: node.id, name: node.name, secondary: path.join(" > ") },
      ...flattenOrganizations(node.children, path)
    ];
  });
}

async function loadOptions(type: AccessType): Promise<AccessOption[]> {
  if (type === "organizations") {
    const response = await organizationsApi.getOrganizations({});
    return flattenOrganizations(response.data.items, []);
  }
  if (type === "users") {
    const response = await usersApi.getUsers({ size: 200, sort: "recent_created" });
    return response.data.items.map((user) => ({
      id: user.id,
      name: user.displayName ?? user.loginName,
      secondary: user.loginName
    }));
  }
  const response = await groupsApi.getUserGroups({});
  return response.data.items.map((group) => ({
    id: group.id,
    name: group.name,
    secondary: group.code
  }));
}

const TITLES: Record<AccessType, string> = {
  organizations: "console.accessControl.picker.titleOrganizations",
  users: "console.accessControl.picker.titleUsers",
  groups: "console.accessControl.picker.titleGroups"
};

export function AccessEditorDialog({
  grantedIds,
  onConfirm,
  onOpenChange,
  type
}: Readonly<{
  grantedIds: string[];
  onConfirm: (ids: string[]) => void;
  onOpenChange: (open: boolean) => void;
  type: AccessType;
}>) {
  const [options, setOptions] = useState<AccessOption[]>([]);
  const [loading, setLoading] = useState(true);
  const [checked, setChecked] = useState<Set<string>>(() => new Set(grantedIds));
  const [needle, setNeedle] = useState("");

  useEffect(() => {
    let active = true;
    setLoading(true);
    loadOptions(type)
      .then((loaded) => {
        if (active) {
          setOptions(loaded);
        }
      })
      .catch(() => {
        toast.error(i18n.t("console.accessControl.messages.loadFailed"));
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [type]);

  const filtered = options.filter((option) => {
    const value = needle.trim().toLowerCase();
    if (value === "") {
      return true;
    }
    return option.name.toLowerCase().includes(value)
      || (option.secondary ?? "").toLowerCase().includes(value);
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
          <DialogTitle>{i18n.t(TITLES[type])}</DialogTitle>
        </DialogHeader>
        <Input
          placeholder={i18n.t("console.accessControl.picker.searchPlaceholder")}
          value={needle}
          onChange={(event) => setNeedle(event.target.value)}
        />
        <div
          className={
            "flex max-h-80 flex-col gap-1 overflow-y-auto rounded-lg border border-border p-2"
          }
        >
          {loading ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              {i18n.t("console.applications.table.loading")}
            </p>
          ) : filtered.length === 0 ? (
            <p className="py-6 text-center text-sm text-muted-foreground">
              {i18n.t("console.accessControl.picker.empty")}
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
                  {option.secondary}
                </span>
              </label>
            ))
          )}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            {i18n.t("console.accessControl.picker.cancel")}
          </Button>
          <Button type="button" onClick={() => onConfirm([...checked])}>
            {i18n.t("console.accessControl.picker.confirm")}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}