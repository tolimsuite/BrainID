import { Link } from "@tanstack/react-router";
import { buttonVariants } from "@brainid/share-ui";

import { i18n } from "../../../i18n";

interface ErrorCardProps {
  code?: string;
  description?: string;
  title?: string;
}

export function ErrorCard({ code, description, title }: Readonly<ErrorCardProps>) {
  return (
    <main className="grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-md rounded-2xl bg-card p-8 text-center text-card-foreground shadow-sm sm:p-10">
        <div className="mx-auto flex size-12 items-center justify-center rounded-full bg-destructive/10 text-destructive">
          <AlertIcon className="size-6" />
        </div>
        <h1 className="mt-5 text-xl font-semibold">
          {title ?? i18n.t("error.generalTitle")}
        </h1>
        <p className="mt-2 text-sm leading-6 text-muted-foreground">
          {description ?? i18n.t("error.generalDescription")}
        </p>
        {code ? (
          <p className="mt-3 inline-block rounded-full bg-muted px-3 py-1 font-mono text-xs text-muted-foreground">
            {code}
          </p>
        ) : null}
        <Link className={buttonVariants({ className: "mt-7 w-full" })} to="/">
          {i18n.t("error.backHome")}
        </Link>
      </section>
    </main>
  );
}

function AlertIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={className}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.8"
      viewBox="0 0 24 24"
    >
      <path d="M12 9v5" />
      <path d="M12 17.5h.01" />
      <path d="M10.3 4.1 2.8 17.2A2 2 0 0 0 4.5 20.2h15a2 2 0 0 0 1.7-3L13.8 4.1a2 2 0 0 0-3.5 0Z" />
    </svg>
  );
}