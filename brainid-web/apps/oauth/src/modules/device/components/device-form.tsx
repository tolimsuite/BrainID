import { Link } from "@tanstack/react-router";
import { Button, Input } from "@brainid/share-ui";
import { useId } from "react";
import type { FormEvent } from "react";

import { i18n } from "../../../i18n";

interface DeviceFormProps {
  code: string;
  onChange: (value: string) => void;
  onSubmit: (event: FormEvent<HTMLFormElement>) => void;
}

export function DeviceForm({ code, onChange, onSubmit }: Readonly<DeviceFormProps>) {
  const codeId = useId();

  return (
    <main className="auth-bg grid min-h-svh place-items-center p-4 sm:p-8">
      <section className="w-full max-w-md rounded-2xl bg-card p-8 text-card-foreground shadow-sm sm:p-10">
        <h1 className="text-center text-xl font-semibold">{i18n.t("device.title")}</h1>
        <p className="mt-2 text-center text-sm text-muted-foreground">{i18n.t("device.subtitle")}</p>
        <form className="mt-7" noValidate onSubmit={onSubmit}>
          <Input
            aria-label={i18n.t("device.codeLabel")}
            autoComplete="off"
            className="h-12 rounded-lg bg-transparent text-center font-mono text-lg tracking-[0.2em] uppercase md:text-lg"
            id={codeId}
            inputMode="text"
            maxLength={64}
            placeholder={i18n.t("device.placeholder")}
            value={code}
            onChange={(event) => onChange(event.target.value.toUpperCase())}
          />
          <Button className="mt-5 h-11 w-full rounded-lg text-base font-semibold" type="submit">
            {i18n.t("device.submit")}
          </Button>
        </form>
        <div className="mt-6 text-center text-sm">
          <Link className="text-muted-foreground hover:text-foreground" to="/login">
            {i18n.t("device.backToLogin")}
          </Link>
        </div>
      </section>
    </main>
  );
}