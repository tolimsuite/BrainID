import type { ReactNode } from "react";

export function FieldRow({
  children,
  hint,
  label,
  required = true
}: Readonly<{
  children: ReactNode;
  hint?: string;
  label: string;
  required?: boolean;
}>) {
  return (
    <div className="grid grid-cols-[150px_minmax(0,1fr)] items-start gap-x-4">
      <div className="pt-2.5 text-right text-sm text-foreground">
        {required ? <span className="mr-0.5 align-middle text-destructive">*</span> : null}
        {label}:
      </div>
      <div className="flex min-w-0 flex-col gap-1.5">
        {children}
        {hint ? <p className="text-xs leading-5 text-muted-foreground">{hint}</p> : null}
      </div>
    </div>
  );
}