import type { ApplicationNode } from "@brainid/api-client";
import { useEffect, useState } from "react";

import { appsApi } from "../../../../lib/applications";

export function useApplicationOptions(): { applications: ApplicationNode[] } {
  const [applications, setApplications] = useState<ApplicationNode[]>([]);

  useEffect(() => {
    let active = true;
    appsApi
      .getApplications({ size: 200, sort: "default" })
      .then((response) => {
        if (active) {
          setApplications(response.data.items);
        }
      })
      .catch(() => {
        if (active) {
          setApplications([]);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  return { applications };
}
