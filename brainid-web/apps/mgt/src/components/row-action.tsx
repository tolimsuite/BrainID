import { Button } from "@brainid/share-ui";
import type { ComponentProps } from "react";

export type RowActionVariant = "link" | "link-success" | "link-destructive";

export function RowAction({
  variant = "link",
  ...props
}: Omit<ComponentProps<typeof Button>, "size" | "variant"> & {
  variant?: RowActionVariant;
}) {
  return <Button className="h-auto p-0" size="sm" variant={variant} {...props} />;
}
