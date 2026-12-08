import { useLocale } from "../../hooks/use-locale";
import { useRestoredSession } from "../../hooks/use-restored-session";
import { ConsentCard } from "./components/consent-card";
import { useConsentContext } from "./hooks/use-consent-context";

export interface ConsentPageProps {
  clientId?: string;
  scope?: string;
  state?: string;
  userCode?: string;
}

export function ConsentPage({ clientId, scope, state, userCode }: Readonly<ConsentPageProps>) {
  useLocale();
  const { session } = useRestoredSession();
  const { context, failed, missingRequest } = useConsentContext(clientId, scope, state);
  const accountName =
    session?.account?.displayName ?? session?.account?.loginName ?? context?.principalName ?? "";

  return (
    <ConsentCard
      accountName={accountName}
      context={context}
      failed={failed}
      missingRequest={missingRequest}
      state={state}
      userCode={userCode}
    />
  );
}