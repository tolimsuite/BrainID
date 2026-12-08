import { toast } from "@brainid/share-ui";
import { useEffect, useState } from "react";

import { i18n } from "../../../i18n";
import { authClient } from "../../../lib/auth";

type SignOutState = "signing-out" | "done";

export function useSignOut(): SignOutState {
  const [state, setState] = useState<SignOutState>("signing-out");

  useEffect(() => {
    let active = true;
    authClient
      .signOut()
      .catch((failure: unknown) => {
        toast.error(failure instanceof Error ? failure.message : i18n.t("logout.failed"));
      })
      .finally(() => {
        if (active) {
          setState("done");
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return state;
}