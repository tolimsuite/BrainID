import { AlertTriangleIcon, RotateCcwIcon } from 'lucide-react';

import { cn } from 'cn';

import { Button } from './ui/button';

type RouteErrorProps = {
  title: string;
  message?: string;
  retryLabel: string;
  onRetry: () => void;
  error?: unknown;
  className?: string;
};

function readErrorMessage(error: unknown): string | undefined {
  if (error instanceof Error && error.message.trim()) {
    return error.message;
  }
  if (typeof error === 'string' && error.trim()) {
    return error;
  }
  return undefined;
}

function RouteError({ title, message, retryLabel, onRetry, error, className }: RouteErrorProps) {
  const detail = message ?? readErrorMessage(error);

  return (
    <section
      data-slot="route-error"
      className={cn(
        'mx-auto flex w-full max-w-md flex-col items-center gap-4 px-6 py-16 text-center',
        className
      )}
    >
      <span className="grid size-10 place-items-center rounded-full bg-destructive/10 text-destructive">
        <AlertTriangleIcon aria-hidden="true" className="size-5" />
      </span>
      <div role="alert" className="flex flex-col gap-1">
        <h1 className="text-lg font-semibold text-foreground">{title}</h1>
        {detail ? <p className="text-sm text-muted-foreground">{detail}</p> : null}
      </div>
      <Button type="button" variant="brand" onClick={onRetry}>
        <RotateCcwIcon aria-hidden="true" className="size-4" />
        {retryLabel}
      </Button>
    </section>
  );
}

export { RouteError };
export type { RouteErrorProps };
