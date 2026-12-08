import { describe, expect, it, vi } from "vitest";

import { attachNavigationProgress } from "../src/lib/navigation-progress";
import type { NavigationEventSource } from "../src/lib/navigation-progress";

function createEventSource() {
  const listeners = new Map<string, Set<() => void>>();
  const source: NavigationEventSource = {
    subscribe(event, listener) {
      const eventListeners = listeners.get(event) ?? new Set();
      eventListeners.add(listener);
      listeners.set(event, eventListeners);
      return () => {
        eventListeners.delete(listener);
      };
    }
  };
  return {
    source,
    emit(event: "onBeforeNavigate" | "onResolved") {
      for (const listener of listeners.get(event) ?? []) {
        listener();
      }
    }
  };
}

describe("attachNavigationProgress", () => {
  it("starts and finishes the progress bar around navigation", () => {
    const { source, emit } = createEventSource();
    const progress = { start: vi.fn(), done: vi.fn() };
    const detach = attachNavigationProgress(source, progress);

    emit("onBeforeNavigate");
    emit("onResolved");

    expect(progress.start).toHaveBeenCalledTimes(1);
    expect(progress.done).toHaveBeenCalledTimes(1);

    detach();
    emit("onBeforeNavigate");

    expect(progress.start).toHaveBeenCalledTimes(1);
  });
});