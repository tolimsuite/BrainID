import { useLocale } from "../../hooks/use-locale";
import { CallbackStatus } from "./components/callback-status";
import { useAuthorizationCode } from "./hooks/use-authorization-code";

export interface CallbackPageProps {
  code?: string;
  state?: string;
}

export function CallbackPage({ code, state }: Readonly<CallbackPageProps>) {
  useLocale();
  const { failed, message } = useAuthorizationCode(code, state);

  return <CallbackStatus failed={failed} message={message} />;
}