import { Link, Outlet, useLocation, useNavigate } from "@tanstack/react-router";
import { useEffect, useState } from "react";

import { useLocale } from "../hooks/use-locale";
import { useRestoredSession } from "../hooks/use-restored-session";
import { i18n } from "../i18n";
import { findMgtNavItem } from "../lib/mgt-nav";
import { CommandSearch } from "./command-search";
import { MgtIcon } from "./mgt-icons";
import { MgtSidebar } from "./mgt-sidebar";

const SIDEBAR_STORAGE_KEY = "brainid.mgt.sidebar";

export function MgtShell() {
  useLocale();
  const navigate = useNavigate();
  const location = useLocation();
  const { session, loading } = useRestoredSession();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(false);

  useEffect(() => {
    setCollapsed(window.localStorage.getItem(SIDEBAR_STORAGE_KEY) === "collapsed");
  }, []);

  useEffect(() => {
    if (loading || session !== null) {
      return;
    }
    // the shell can still be mounted while the router moves to the sign-in routes
    if (location.pathname === "/login" || location.pathname === "/forgot-password") {
      return;
    }
    const redirect = `${location.pathname}${location.searchStr}`;
    void navigate({ to: "/login", search: { redirect }, replace: true });
  }, [loading, session, location.pathname, location.searchStr, navigate]);

  useEffect(() => {
    if (!drawerOpen) {
      return;
    }
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setDrawerOpen(false);
      }
    }
    window.addEventListener("keydown", onKeyDown);
    return () => {
      window.removeEventListener("keydown", onKeyDown);
    };
  }, [drawerOpen]);

  function toggleCollapsed() {
    setCollapsed((previous) => {
      const next = !previous;
      window.localStorage.setItem(SIDEBAR_STORAGE_KEY, next ? "collapsed" : "expanded");
      return next;
    });
  }

  if (loading || session === null) {
    return <div className="min-h-svh bg-sidebar" />;
  }

  const account = session.account;
  const accountName = account?.displayName?.trim() || account?.loginName || "BrainID";
  const loginName = account?.loginName ?? "";
  const current = findMgtNavItem(location.pathname);
  const sectionLabel = current ? i18n.t(current.labelKey) : i18n.t("app.title");

  return (
    <div className="flex h-dvh overflow-hidden bg-sidebar text-sidebar-foreground">
      <div className="hidden md:flex">
        <MgtSidebar
          accountName={accountName}
          collapsed={collapsed}
          loginName={loginName}
        />
      </div>

      {drawerOpen ? (
        <div className="fixed inset-0 z-40 md:hidden">
          <button
            aria-label={i18n.t("console.mobile.close")}
            className="absolute inset-0 bg-foreground/40"
            type="button"
            onClick={() => setDrawerOpen(false)}
          />
          <div
            aria-label={i18n.t("console.nav.label")}
            aria-modal="true"
            className="absolute inset-y-0 left-0 shadow-xl"
            role="dialog"
          >
            <MgtSidebar
              accountName={accountName}
              loginName={loginName}
              onNavigate={() => setDrawerOpen(false)}
            />
          </div>
        </div>
      ) : null}

      <div className="flex min-h-0 min-w-0 flex-1 flex-col overflow-hidden md:m-2 md:ml-0 md:rounded-xl md:border md:border-border md:bg-background md:text-foreground md:shadow-sm">
        <header className="flex h-14 shrink-0 items-center gap-2 border-b border-border px-3 md:px-4">
          <button
            aria-label={i18n.t("console.mobile.open")}
            className="-ml-1 flex size-9 items-center justify-center rounded-lg text-muted-foreground transition-colors outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 md:hidden"
            type="button"
            onClick={() => setDrawerOpen(true)}
          >
            <MgtIcon className="size-5" name="menu" />
          </button>
          <button
            aria-label={
              collapsed ? i18n.t("console.sidebar.expand") : i18n.t("console.sidebar.collapse")
            }
            className="-ml-1 hidden size-9 items-center justify-center rounded-lg text-muted-foreground transition-colors outline-none hover:bg-accent hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 md:flex"
            type="button"
            onClick={toggleCollapsed}
          >
            <MgtIcon className="size-5" name="panel" />
          </button>
          <div className="ml-1 flex min-w-0 items-center gap-2 text-sm">
            <Link className="shrink-0 text-muted-foreground hover:text-foreground" to="/">
              {i18n.t("console.breadcrumb")}
            </Link>
            <span aria-hidden="true" className="text-muted-foreground">
              /
            </span>
            <span className="truncate font-medium">{sectionLabel}</span>
          </div>
          <div className="ml-auto flex shrink-0 items-center">
            <CommandSearch />
          </div>
        </header>
        <div className="flex min-h-0 min-w-0 flex-1 flex-col overflow-x-hidden overflow-y-auto">
          <Outlet />
        </div>
      </div>
    </div>
  );
}