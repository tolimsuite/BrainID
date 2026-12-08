export interface ThrottledFunction<TArgs extends unknown[]> {
  (...args: TArgs): void;
  cancel(): void;
}

export function throttle<TArgs extends unknown[]>(
  callback: (...args: TArgs) => void,
  intervalMs: number
): ThrottledFunction<TArgs> {
  let lastCall = Number.NEGATIVE_INFINITY;
  let timer: ReturnType<typeof setTimeout> | undefined;
  let pendingArgs: TArgs | undefined;

  function invoke(args: TArgs): void {
    lastCall = Date.now();
    callback(...args);
  }

  return Object.assign(
    (...args: TArgs): void => {
      const remaining = intervalMs - (Date.now() - lastCall);
      if (remaining <= 0) {
        if (timer !== undefined) {
          clearTimeout(timer);
        }
        timer = undefined;
        pendingArgs = undefined;
        invoke(args);
        return;
      }
      pendingArgs = args;
      if (timer === undefined) {
        timer = setTimeout(() => {
          timer = undefined;
          if (pendingArgs !== undefined) {
            const argsToInvoke = pendingArgs;
            pendingArgs = undefined;
            invoke(argsToInvoke);
          }
        }, remaining);
      }
    },
    {
      cancel(): void {
        if (timer !== undefined) {
          clearTimeout(timer);
        }
        timer = undefined;
        pendingArgs = undefined;
      }
    }
  );
}
