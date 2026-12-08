import { Cancel01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { cn } from "@brainid/share-ui";
import { useEffect } from "react";
import type { ReactNode } from "react";
import { createPortal } from "react-dom";

import { i18n } from "../i18n";

interface ModalProps {
  children: ReactNode;
  className?: string;
  onClose: () => void;
  title: string;
}

export function Modal({ children, className, onClose, title }: Readonly<ModalProps>) {
  useEffect(() => {
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        onClose();
      }
    }
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [onClose]);

  return createPortal(
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-foreground/30 p-4"
      onPointerDown={onClose}
    >
      <div
        aria-label={title}
        aria-modal="true"
        className={cn(
          "w-full rounded-xl border border-border bg-popover p-5 text-popover-foreground shadow-xl",
          className ?? "max-w-md"
        )}
        role="dialog"
        onPointerDown={(event) => event.stopPropagation()}
      >
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 className="text-base font-semibold">{title}</h2>
          <button
            aria-label={i18n.t("console.common.close")}
            className="flex size-7 items-center justify-center rounded-md text-muted-foreground transition-colors outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
            type="button"
            onClick={onClose}
          >
            <HugeiconsIcon icon={Cancel01Icon} size={16} strokeWidth={1.7} />
          </button>
        </div>
        {children}
      </div>
    </div>,
    document.body
  );
}