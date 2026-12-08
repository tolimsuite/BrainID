import { Cancel01Icon, CornerDownLeftIcon, Search01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useNavigate } from "@tanstack/react-router";
import type { LinkProps } from "@tanstack/react-router";
import { cn } from "@brainid/share-ui";
import { useEffect, useRef, useState } from "react";
import type { KeyboardEvent } from "react";
import { createPortal } from "react-dom";

import { useLocale } from "../hooks/use-locale";
import { i18n } from "../i18n";
import { mgtNavGroups } from "../lib/mgt-nav";

interface SearchEntry {
  group: string;
  label: string;
  to: string;
}

export function CommandSearch() {
  useLocale();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [activeIndex, setActiveIndex] = useState(0);
  const inputRef = useRef<HTMLInputElement>(null);

  const entries: SearchEntry[] = [];
  for (const group of mgtNavGroups) {
    for (const item of group.items) {
      if (item.to) {
        entries.push({ group: i18n.t(group.labelKey), label: i18n.t(item.labelKey), to: item.to });
      }
      for (const child of item.children ?? []) {
        entries.push({
          group: i18n.t(group.labelKey),
          label: i18n.t(child.labelKey),
          to: child.to
        });
      }
    }
  }

  const normalized = query.trim().toLowerCase();
  const matches =
    normalized === ""
      ? entries
      : entries.filter((entry) =>
          `${entry.group} ${entry.label}`.toLowerCase().includes(normalized)
        );

  useEffect(() => {
    function onKeyDown(event: globalThis.KeyboardEvent) {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
        event.preventDefault();
        setOpen((previous) => !previous);
      }
    }
    window.addEventListener("keydown", onKeyDown);
    return () => {
      window.removeEventListener("keydown", onKeyDown);
    };
  }, []);

  useEffect(() => {
    if (open) {
      setActiveIndex(0);
      inputRef.current?.focus();
    } else {
      setQuery("");
    }
  }, [open]);

  useEffect(() => {
    setActiveIndex(0);
  }, [query]);

  function close() {
    setOpen(false);
  }

  function select(entry: SearchEntry) {
    setOpen(false);
    void navigate({ to: entry.to as LinkProps["to"] });
  }

  function onInputKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    if (event.key === "ArrowDown") {
      event.preventDefault();
      setActiveIndex((index) => Math.min(index + 1, Math.max(matches.length - 1, 0)));
      return;
    }
    if (event.key === "ArrowUp") {
      event.preventDefault();
      setActiveIndex((index) => Math.max(index - 1, 0));
      return;
    }
    if (event.key === "Enter") {
      const target = matches[activeIndex];
      if (target) {
        select(target);
      }
      return;
    }
    if (event.key === "Escape") {
      event.stopPropagation();
      close();
    }
  }

  return (
    <>
      <button
        aria-label={i18n.t("console.search.label")}
        className="flex h-9 w-9 items-center justify-center rounded-lg border border-border bg-background text-sm text-muted-foreground shadow-xs transition-colors outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 sm:w-56 sm:justify-between sm:px-2.5"
        type="button"
        onClick={() => setOpen(true)}
      >
        <span className="flex items-center gap-2">
          <HugeiconsIcon icon={Search01Icon} size={16} strokeWidth={1.7} />
          <span className="hidden sm:inline">{i18n.t("console.search.placeholder")}</span>
        </span>
        <kbd className="hidden items-center rounded border border-border bg-muted px-1.5 py-0.5 text-[10px] font-medium sm:inline-flex">
          ⌘K
        </kbd>
      </button>

      {open
        ? createPortal(
            <div
              className="fixed inset-0 z-50 flex items-start justify-center bg-foreground/30 p-4 pt-[12vh]"
              onPointerDown={close}
            >
              <div
                aria-label={i18n.t("console.search.label")}
                aria-modal="true"
                className="w-full max-w-xl overflow-hidden rounded-xl border border-border bg-popover text-popover-foreground shadow-xl"
                role="dialog"
                onPointerDown={(event) => event.stopPropagation()}
              >
                <div className="flex items-center gap-2 border-b border-border px-3">
                  <HugeiconsIcon
                    className="text-muted-foreground"
                    icon={Search01Icon}
                    size={16}
                    strokeWidth={1.7}
                  />
                  <input
                    aria-label={i18n.t("console.search.label")}
                    className="h-12 min-w-0 flex-1 bg-transparent text-sm outline-none placeholder:text-muted-foreground"
                    placeholder={i18n.t("console.search.placeholder")}
                    ref={inputRef}
                    value={query}
                    onChange={(event) => setQuery(event.target.value)}
                    onKeyDown={onInputKeyDown}
                  />
                  <button
                    aria-label={i18n.t("console.search.close")}
                    className="flex size-7 items-center justify-center rounded-md text-muted-foreground transition-colors outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
                    type="button"
                    onClick={close}
                  >
                    <HugeiconsIcon icon={Cancel01Icon} size={16} strokeWidth={1.7} />
                  </button>
                </div>

                {matches.length === 0 ? (
                  <p className="px-3 py-8 text-center text-sm text-muted-foreground">
                    {i18n.t("console.search.empty")}
                  </p>
                ) : (
                  <ul className="max-h-80 overflow-y-auto p-1.5" role="listbox">
                    {matches.map((entry, index) => (
                      <li key={`${entry.group}:${entry.label}:${entry.to}`}>
                        <button
                          aria-selected={index === activeIndex}
                          className={cn(
                            "flex h-9 w-full items-center gap-3 rounded-md px-2 text-sm outline-none",
                            index === activeIndex
                              ? "bg-primary/10 font-medium text-primary"
                              : "text-foreground/80 hover:bg-accent hover:text-foreground"
                          )}
                          role="option"
                          type="button"
                          onClick={() => select(entry)}
                          onMouseEnter={() => setActiveIndex(index)}
                        >
                          <span className="min-w-0 flex-1 truncate text-left">{entry.label}</span>
                          <span className="shrink-0 text-xs font-normal text-muted-foreground">
                            {entry.group}
                          </span>
                        </button>
                      </li>
                    ))}
                  </ul>
                )}

                <div className="flex items-center gap-4 border-t border-border px-3 py-2 text-xs text-muted-foreground">
                  <span>↑↓ {i18n.t("console.search.navigate")}</span>
                  <span className="flex items-center gap-1">
                    <HugeiconsIcon icon={CornerDownLeftIcon} size={12} strokeWidth={1.7} />
                    {i18n.t("console.search.open")}
                  </span>
                  <span>esc {i18n.t("console.search.close")}</span>
                </div>
              </div>
            </div>,
            document.body
          )
        : null}
    </>
  );
}