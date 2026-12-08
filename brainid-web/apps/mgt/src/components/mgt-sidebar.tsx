import { Link, useLocation } from "@tanstack/react-router";
import type { LinkProps } from "@tanstack/react-router";
import { Sidebar } from "@brainid/share-ui";

import { useLocale } from "../hooks/use-locale";
import { i18n } from "../i18n";
import { activeNavPath, mgtNavGroups } from "../lib/mgt-nav";
import { authClient } from "../lib/auth";
import { brainIdLogo } from "../lib/assets";

interface MgtSidebarProps {
  accountName: string;
  collapsed?: boolean;
  loginName: string;
  onNavigate?: () => void;
}

export function MgtSidebar({
  accountName,
  collapsed,
  loginName,
  onNavigate
}: Readonly<MgtSidebarProps>) {
  useLocale();
  const location = useLocation();
  const activePath = activeNavPath(location.pathname);

  const groups = mgtNavGroups.map((group) => ({
    label: i18n.t(group.labelKey),
    items: group.items.map((item) => ({
      children: item.children?.map((child) => ({
        label: i18n.t(child.labelKey),
        to: child.to
      })),
      icon: item.icon,
      label: i18n.t(item.labelKey),
      to: item.to
    }))
  }));

  async function signOut() {
    try {
      await authClient.signOut();
    } finally {
      window.location.assign("/login");
    }
  }

  return (
    <Sidebar
      accountName={accountName}
      activePath={activePath}
      collapsed={collapsed}
      groups={groups}
      labels={{
        navigation: i18n.t("console.nav.label"),
        signOut: i18n.t("console.signOut")
      }}
      loginName={loginName}
      logoSrc={brainIdLogo}
      onNavigate={onNavigate}
      onSignOut={signOut}
      renderLink={({ children, to, ...props }) => (
        <Link {...props} to={to as LinkProps["to"]}>
          {children}
        </Link>
      )}
      subtitle={i18n.t("console.brandSubtitle")}
      title={i18n.t("app.title")}
    />
  );
}