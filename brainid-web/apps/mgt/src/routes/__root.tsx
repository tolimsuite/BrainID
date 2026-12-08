import { HeadContent, Outlet, Scripts, createRootRoute } from "@tanstack/react-router";
import { Toaster } from "@brainid/share-ui";
import type { ReactNode } from "react";

import { LocaleToggle } from "../components/locale-toggle";
import { NavigationProgress } from "../components/navigation-progress";
import { useDocumentTitle } from "../hooks/use-document-title";
import { useInitialLocale } from "../hooks/use-initial-locale";
import { brainIdLogo } from "../lib/assets";
import { GeneralErrorPage, NotFoundPage } from "../modules/error";
import "../styles/styles.scss";

export const Route = createRootRoute({
  head: () => ({
    meta: [
      { charSet: "utf-8" },
      { name: "viewport", content: "width=device-width, initial-scale=1" },
      { title: "BrainID Access Control" }
    ],
    links: [{ rel: "icon", href: brainIdLogo, type: "image/svg+xml" }]
  }),
  errorComponent: GeneralErrorPage,
  notFoundComponent: NotFoundPage,
  component: RootComponent
});

function RootComponent() {
  useDocumentTitle();
  const localeReady = useInitialLocale();
  return (
    <RootDocument>
      {localeReady ? (
        <>
          <NavigationProgress />
          <Outlet />
          <LocaleToggle />
          <Toaster />
        </>
      ) : (
        <div className="min-h-svh" />
      )}
    </RootDocument>
  );
}

function RootDocument({ children }: Readonly<{ children: ReactNode }>) {
  return (
    <html lang="en">
      <head>
        <HeadContent />
      </head>
      <body>
        {children}
        <Scripts />
      </body>
    </html>
  );
}