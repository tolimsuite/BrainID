import { useRouter } from "@tanstack/react-router";
import NProgress from "nprogress";
import { useEffect } from "react";

import { attachNavigationProgress } from "../lib/navigation-progress";

export function NavigationProgress() {
  const router = useRouter();

  useEffect(() => {
    NProgress.configure({ showSpinner: false });
    const detach = attachNavigationProgress(router, NProgress);
    return () => {
      detach();
      NProgress.done();
    };
  }, [router]);

  return null;
}