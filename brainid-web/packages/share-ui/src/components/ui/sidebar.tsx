import { ChevronRightIcon, Logout01Icon, UnfoldMoreIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import type { IconSvgElement } from "@hugeicons/react";
import { useEffect, useState } from "react";
import type { MouseEvent, ReactNode } from "react";

import { cn } from "../../lib/utils";

export interface SidebarLinkChild {
  label: string;
  to: string;
}

export interface SidebarLinkItem {
  children?: SidebarLinkChild[];
  icon: IconSvgElement;
  label: string;
  to?: string;
}

export interface SidebarGroupData {
  items: SidebarLinkItem[];
  label: string;
}

export interface SidebarLinkRenderArgs {
  "aria-current"?: "page";
  "aria-label"?: string;
  children: ReactNode;
  className: string;
  onClick?: () => void;
  title?: string;
  to: string;
}

export interface SidebarProps {
  accountName: string;
  activePath?: string;
  collapsed?: boolean;
  groups: SidebarGroupData[];
  labels: {
    navigation: string;
    signOut: string;
  };
  loginName: string;
  logoSrc: string;
  onNavigate?: () => void;
  onSignOut: () => void;
  renderLink: (args: SidebarLinkRenderArgs) => ReactNode;
  subtitle: string;
  title: string;
}

interface ChildrenFlyout {
  item: SidebarLinkItem;
  left: number;
  top: number;
}

interface UserFlyout {
  bottom: number;
  left: number;
}

const navItemBase =
  "flex h-8 w-full items-center gap-2 rounded-md px-2 text-sm outline-none transition-colors focus-visible:ring-3 focus-visible:ring-sidebar-ring/50";

function navItemClass(active: boolean, collapsed: boolean, branch = false): string {
  return cn(
    navItemBase,
    active
      ? "bg-primary/10 font-medium text-primary [&_svg]:text-primary"
      : branch
        ? "font-medium text-sidebar-foreground [&_svg]:text-primary"
        : "text-sidebar-foreground/80 hover:bg-sidebar-accent/30 hover:text-sidebar-foreground [&_svg]:text-sidebar-foreground/60",
    collapsed && "justify-center px-0"
  );
}

function subItemClass(active: boolean): string {
  return cn(
    "flex h-7 w-full items-center rounded-md px-2 text-sm outline-none transition-colors focus-visible:ring-3 focus-visible:ring-sidebar-ring/50",
    active
      ? "bg-primary/10 font-medium text-primary"
      : "text-sidebar-foreground/80 hover:bg-sidebar-accent/30 hover:text-sidebar-foreground"
  );
}

const flyoutClass =
  "fixed z-50 rounded-lg border border-border bg-popover p-1.5 text-popover-foreground shadow-lg";

function Sidebar({
  accountName,
  activePath,
  collapsed = false,
  groups,
  labels,
  loginName,
  logoSrc,
  onNavigate,
  onSignOut,
  renderLink,
  subtitle,
  title
}: Readonly<SidebarProps>) {
  const [openItems, setOpenItems] = useState<Set<string>>(new Set());
  const [childrenFlyout, setChildrenFlyout] = useState<ChildrenFlyout | null>(null);
  const [userFlyout, setUserFlyout] = useState<UserFlyout | null>(null);
  const flyoutOpen = childrenFlyout !== null || userFlyout !== null;

  useEffect(() => {
    const activeParents = groups
      .flatMap((group) => group.items)
      .filter((item) => item.children?.some((child) => child.to === activePath));
    if (activeParents.length === 0) {
      return;
    }
    setOpenItems((previous) => {
      const next = new Set(previous);
      for (const item of activeParents) {
        next.add(item.label);
      }
      return next;
    });
  }, [activePath]);

  useEffect(() => {
    setChildrenFlyout(null);
    setUserFlyout(null);
  }, [activePath]);

  useEffect(() => {
    if (!flyoutOpen) {
      return;
    }
    function closeFlyouts() {
      setChildrenFlyout(null);
      setUserFlyout(null);
    }
    function onPointerDown(event: globalThis.MouseEvent) {
      const target = event.target as Element | null;
      if (
        target?.closest("[data-sidebar-flyout]") ||
        target?.closest("[data-sidebar-flyout-trigger]")
      ) {
        return;
      }
      closeFlyouts();
    }
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        closeFlyouts();
      }
    }
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    window.addEventListener("scroll", closeFlyouts, true);
    window.addEventListener("resize", closeFlyouts);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
      window.removeEventListener("scroll", closeFlyouts, true);
      window.removeEventListener("resize", closeFlyouts);
    };
  }, [flyoutOpen]);

  function toggleItem(label: string) {
    setOpenItems((previous) => {
      const next = new Set(previous);
      if (next.has(label)) {
        next.delete(label);
      } else {
        next.add(label);
      }
      return next;
    });
  }

  function toggleChildrenFlyout(event: MouseEvent<HTMLButtonElement>, item: SidebarLinkItem) {
    if (childrenFlyout?.item.label === item.label) {
      setChildrenFlyout(null);
      return;
    }
    const rect = event.currentTarget.getBoundingClientRect();
    setUserFlyout(null);
    setChildrenFlyout({
      item,
      left: rect.right + 8,
      top: Math.max(8, Math.min(rect.top, window.innerHeight - 320))
    });
  }

  function toggleUserFlyout(event: MouseEvent<HTMLButtonElement>) {
    if (userFlyout) {
      setUserFlyout(null);
      return;
    }
    const rect = event.currentTarget.getBoundingClientRect();
    setChildrenFlyout(null);
    setUserFlyout({
      bottom: window.innerHeight - rect.bottom,
      left: rect.right + 8
    });
  }

  const initial = Array.from(accountName.trim() || loginName)[0]?.toUpperCase() ?? "?";

  return (
    <aside
      className={cn(
        "relative flex h-full shrink-0 flex-col bg-sidebar text-sidebar-foreground transition-[width] duration-200 ease-linear motion-reduce:transition-none",
        collapsed ? "w-[3.5rem]" : "w-64"
      )}
    >
      <div className={cn("flex shrink-0 flex-col gap-2", collapsed ? "p-3" : "p-2")}>
        {renderLink({
          "aria-label": title,
          children: (
            <>
              <img alt="" className="size-8 shrink-0" src={logoSrc} />
              {collapsed ? null : (
                <div className="grid min-w-0 flex-1 leading-tight">
                  <span className="truncate text-sm font-semibold">{title}</span>
                  <span className="truncate text-xs text-muted-foreground">{subtitle}</span>
                </div>
              )}
            </>
          ),
          className: cn(
            "flex items-center gap-2.5 rounded-lg outline-none hover:bg-sidebar-accent/30 focus-visible:ring-3 focus-visible:ring-sidebar-ring/50",
            collapsed ? "h-8 w-full justify-center" : "h-12 px-2"
          ),
          onClick: onNavigate,
          to: "/"
        })}
      </div>

      <nav
        aria-label={labels.navigation}
        className="flex min-h-0 flex-1 flex-col gap-2 overflow-y-auto"
      >
        {groups.map((group) => (
          <div className={cn("w-full", collapsed ? "p-3" : "p-2")} key={group.label}>
            {collapsed ? null : (
              <p className="flex h-8 shrink-0 items-center rounded-md px-2 text-xs font-medium text-sidebar-foreground/70">
                {group.label}
              </p>
            )}
            <ul className="flex w-full flex-col gap-0.5">
              {group.items.map((item) => {
                const childList = item.children ?? [];
                const hasActiveChild = childList.some((child) => child.to === activePath);
                const open = openItems.has(item.label);

                if (childList.length > 0) {
                  return (
                    <li key={item.label}>
                      <button
                        aria-expanded={
                          collapsed ? childrenFlyout?.item.label === item.label : open
                        }
                        aria-haspopup={collapsed ? "menu" : undefined}
                        className={navItemClass(false, collapsed, hasActiveChild)}
                        data-sidebar-flyout-trigger
                        title={collapsed ? item.label : undefined}
                        type="button"
                        onClick={(event) =>
                          collapsed ? toggleChildrenFlyout(event, item) : toggleItem(item.label)
                        }
                      >
                        <HugeiconsIcon icon={item.icon} size={16} strokeWidth={1.7} />
                        {collapsed ? null : (
                          <>
                            <span className="min-w-0 flex-1 truncate text-left">{item.label}</span>
                            <HugeiconsIcon
                              className={cn(
                                "ml-auto text-muted-foreground transition-transform duration-200 motion-reduce:transition-none",
                                open && "rotate-90"
                              )}
                              icon={ChevronRightIcon}
                              size={16}
                              strokeWidth={1.7}
                            />
                          </>
                        )}
                      </button>
                      {open && !collapsed ? (
                        <ul className="mx-3.5 mt-1 flex flex-col gap-1 border-l border-sidebar-border px-2.5 py-0.5">
                          {childList.map((child) => {
                            const active = child.to === activePath;
                            return (
                              <li key={child.to}>
                                {renderLink({
                                  "aria-current": active ? "page" : undefined,
                                  children: <span className="truncate">{child.label}</span>,
                                  className: subItemClass(active),
                                  onClick: onNavigate,
                                  to: child.to
                                })}
                              </li>
                            );
                          })}
                        </ul>
                      ) : null}
                    </li>
                  );
                }

                const active = item.to !== undefined && item.to === activePath;
                return (
                  <li key={item.label}>
                    {renderLink({
                      "aria-current": active ? "page" : undefined,
                      "aria-label": collapsed ? item.label : undefined,
                      children: (
                        <>
                          <HugeiconsIcon icon={item.icon} size={16} strokeWidth={1.7} />
                          {collapsed ? null : <span className="truncate">{item.label}</span>}
                        </>
                      ),
                      className: navItemClass(active, collapsed),
                      onClick: onNavigate,
                      title: collapsed ? item.label : undefined,
                      to: item.to ?? "/"
                    })}
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>

      <div className={cn("flex flex-col", collapsed ? "p-3" : "p-2")}>
        <button
          aria-expanded={userFlyout !== null}
          aria-haspopup="menu"
          className={cn(
            "flex w-full items-center gap-2.5 rounded-lg text-left outline-none",
            "transition-colors hover:bg-sidebar-accent/30 focus-visible:ring-3 focus-visible:ring-sidebar-ring/50",
            collapsed ? "h-8 justify-center" : "h-12 px-2"
          )}
          data-sidebar-flyout-trigger
          title={collapsed ? accountName : undefined}
          type="button"
          onClick={toggleUserFlyout}
        >
          <span
            aria-hidden="true"
            className="flex size-8 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-semibold text-muted-foreground"
          >
            {initial}
          </span>
          {collapsed ? null : (
            <>
              <div className="grid min-w-0 flex-1 leading-tight">
                <span className="truncate text-sm font-medium">{accountName}</span>
                <span className="truncate text-xs text-muted-foreground">{loginName}</span>
              </div>
              <HugeiconsIcon
                className="ml-auto text-muted-foreground"
                icon={UnfoldMoreIcon}
                size={16}
                strokeWidth={1.7}
              />
            </>
          )}
        </button>
      </div>

      {childrenFlyout ? (
        <div
          aria-label={childrenFlyout.item.label}
          className={cn(flyoutClass, "w-60")}
          data-sidebar-flyout
          style={{ left: childrenFlyout.left, top: childrenFlyout.top }}
        >
          <div className="flex items-center gap-2 border-b border-border px-2 pt-1.5 pb-2 text-sm font-medium">
            <HugeiconsIcon
              className="text-muted-foreground"
              icon={childrenFlyout.item.icon}
              size={16}
              strokeWidth={1.7}
            />
            <span className="min-w-0 flex-1 truncate">{childrenFlyout.item.label}</span>
            <span className="text-xs font-normal text-muted-foreground tabular-nums">
              {childrenFlyout.item.children?.length ?? 0}
            </span>
          </div>
          <ul className="flex flex-col gap-0.5 pt-1">
            {childrenFlyout.item.children?.map((child) => {
              const active = child.to === activePath;
              return (
                <li key={child.to}>
                  {renderLink({
                    "aria-current": active ? "page" : undefined,
                    children: child.label,
                    className: cn(
                      "flex h-8 items-center rounded-md px-2 text-sm outline-none focus-visible:ring-3 focus-visible:ring-ring/50",
                      active
                        ? "bg-primary/10 font-medium text-primary"
                        : "text-foreground/80 hover:bg-accent hover:text-foreground"
                    ),
                    onClick: () => {
                      setChildrenFlyout(null);
                      onNavigate?.();
                    },
                    to: child.to
                  })}
                </li>
              );
            })}
          </ul>
        </div>
      ) : null}

      {userFlyout ? (
        <div
          className={cn(flyoutClass, "w-64")}
          data-sidebar-flyout
          style={{ bottom: userFlyout.bottom, left: userFlyout.left }}
        >
          <div className="flex items-center gap-2 px-2 py-2">
            <span
              aria-hidden="true"
              className="flex size-8 shrink-0 items-center justify-center rounded-full bg-muted text-xs font-semibold text-muted-foreground"
            >
              {initial}
            </span>
            <div className="grid min-w-0 flex-1 leading-tight">
              <span className="truncate text-sm font-medium">{accountName}</span>
              <span className="truncate text-xs text-muted-foreground">{loginName}</span>
            </div>
          </div>
          <div className="my-1 border-t border-border" />
          <button
            className="flex h-8 w-full items-center gap-2 rounded-md px-2 text-sm text-foreground/80 outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50"
            type="button"
            onClick={onSignOut}
          >
            <HugeiconsIcon icon={Logout01Icon} size={16} strokeWidth={1.7} />
            {labels.signOut}
          </button>
        </div>
      ) : null}
    </aside>
  );
}

export { Sidebar };