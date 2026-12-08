export interface DebouncedFunction<TArgs extends unknown[]> {
  (...args: TArgs): void;
  cancel(): void;
  flush(): void;
}

export function debounce<TArgs extends unknown[]>(
  callback: (...args: TArgs) => void,
  delayMs: number
): DebouncedFunction<TArgs> {
  let timer: ReturnType<typeof setTimeout> | undefined;
  let pendingArgs: TArgs | undefined;

  function invoke(): void {
    timer = undefined;
    if (pendingArgs === undefined) {
      return;
    }
    const args = pendingArgs;
    pendingArgs = undefined;
    callback(...args);
  }

  return Object.assign(
    (...args: TArgs): void => {
      pendingArgs = args;
      if (timer !== undefined) {
        clearTimeout(timer);
      }
      timer = setTimeout(invoke, delayMs);
    },
    {
      cancel(): void {
        if (timer !== undefined) {
          clearTimeout(timer);
        }
        timer = undefined;
        pendingArgs = undefined;
      },
      flush(): void {
        if (timer !== undefined) {
          clearTimeout(timer);
        }
        invoke();
      }
    }
  );
}
