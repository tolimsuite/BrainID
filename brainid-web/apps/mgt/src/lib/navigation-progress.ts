export interface NavigationEventSource {
  subscribe(event: "onBeforeNavigate" | "onResolved", listener: () => void): () => void;
}

export interface NavigationProgress {
  start(): void;
  done(): void;
}

export function attachNavigationProgress(
  router: NavigationEventSource,
  progress: NavigationProgress
): () => void {
  const stop = router.subscribe("onBeforeNavigate", () => progress.start());
  const finish = router.subscribe("onResolved", () => progress.done());
  return () => {
    stop();
    finish();
  };
}