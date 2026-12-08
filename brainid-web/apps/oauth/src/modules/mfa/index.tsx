import { useLocale } from "../../hooks/use-locale";
import { MfaForm } from "./components/mfa-form";
import { useMfaVerification } from "./hooks/use-mfa-verification";

export function MfaPage() {
  useLocale();
  const { busy, code, setCode, submit } = useMfaVerification();

  return <MfaForm busy={busy} code={code} onChange={setCode} onSubmit={submit} />;
}