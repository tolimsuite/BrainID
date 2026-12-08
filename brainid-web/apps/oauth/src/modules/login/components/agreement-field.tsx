import { cn } from "@brainid/share-ui";

import { i18n } from "../../../i18n";

interface AgreementFieldProps {
  agreed: boolean;
  id: string;
  onChange: (agreed: boolean) => void;
}

export function AgreementField({ agreed, id, onChange }: Readonly<AgreementFieldProps>) {
  return (
    <div className="mt-5 flex flex-wrap items-center gap-x-1.5 gap-y-2 text-sm text-muted-foreground">
      <label className="flex items-center gap-2" htmlFor={id}>
        <input
          checked={agreed}
          className="peer sr-only"
          id={id}
          type="checkbox"
          onChange={(event) => onChange(event.target.checked)}
        />
        <span
          aria-hidden="true"
          className={cn(
            "flex size-5 items-center justify-center rounded-full border transition-colors peer-focus-visible:ring-3 peer-focus-visible:ring-ring/50",
            agreed ? "border-primary bg-primary" : "border-input bg-background"
          )}
        >
          {agreed ? <CheckIcon className="text-primary-foreground" /> : null}
        </span>
        {i18n.t("login.agreePrefix")}
      </label>
      <button className="font-medium text-foreground hover:underline" type="button">
        {i18n.t("login.terms")}
      </button>
      <span>{i18n.t("login.and")}</span>
      <button className="font-medium text-foreground hover:underline" type="button">
        {i18n.t("login.privacy")}
      </button>
    </div>
  );
}

function CheckIcon({ className }: Readonly<{ className?: string }>) {
  return (
    <svg
      aria-hidden="true"
      className={cn("size-3", className)}
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="2"
      viewBox="0 0 12 12"
    >
      <path d="M2 6.3 4.7 9 10 3.5" />
    </svg>
  );
}