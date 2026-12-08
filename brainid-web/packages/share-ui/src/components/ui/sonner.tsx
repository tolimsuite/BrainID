"use client";

import { cn } from "cn";
import type * as React from "react";
import { Toaster as Sonner, toast } from "sonner";
import type { ToasterProps } from "sonner";

function Toaster({ className, ...props }: ToasterProps) {
  return (
    <Sonner
      className={cn("toaster group", className)}
      position="top-center"
      style={
        {
          "--normal-bg": "var(--popover)",
          "--normal-text": "var(--popover-foreground)",
          "--normal-border": "var(--border)"
        } as React.CSSProperties
      }
      {...props}
    />
  );
}

export { Toaster, toast };