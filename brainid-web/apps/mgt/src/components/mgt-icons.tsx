import { cn } from "@brainid/share-ui";
import type { ReactNode } from "react";

type IconName = "menu" | "panel";

export function MgtIcon({ name, className }: Readonly<{ name: IconName; className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={cn("size-4.5 shrink-0", className)}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.6"
      viewBox="0 0 24 24"
    >
      {paths[name]}
    </svg>
  );
}

const paths: Record<IconName, ReactNode> = {
  menu: (
    <>
      <path d="M4 6.5h16" />
      <path d="M4 12h16" />
      <path d="M4 17.5h16" />
    </>
  ),
  panel: (
    <>
      <rect height="16" rx="2" width="17" x="3.5" y="4" />
      <path d="M9.5 4v16" />
      <path d="M5.7 8h1.6" />
      <path d="M5.7 11h1.6" />
    </>
  )
};