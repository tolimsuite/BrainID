import { useLocale } from "../../hooks/use-locale";
import { LogoutStatus } from "./components/logout-status";
import { useSignOut } from "./hooks/use-sign-out";

export function LogoutPage() {
  useLocale();
  const state = useSignOut();

  return <LogoutStatus state={state} />;
}