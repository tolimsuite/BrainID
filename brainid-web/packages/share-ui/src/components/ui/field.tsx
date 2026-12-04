import type { ComponentProps } from 'react';

import { cn } from '@brainid/share-ui/lib/utils';
import { Label } from '@brainid/share-ui/components/ui/label';

function FieldGroup({ className, ...props }: ComponentProps<'div'>) {
  return (
    <div
      data-slot="field-group"
      className={cn('flex w-full flex-col gap-6', className)}
      {...props}
    />
  );
}

function Field({ className, ...props }: ComponentProps<'div'>) {
  return (
    <div
      role="group"
      data-slot="field"
      className={cn('flex w-full flex-col gap-2', className)}
      {...props}
    />
  );
}

function FieldLabel({ className, ...props }: ComponentProps<typeof Label>) {
  return (
    <Label
      data-slot="field-label"
      className={cn('flex w-fit items-center gap-2 leading-snug', className)}
      {...props}
    />
  );
}

function FieldDescription({ className, ...props }: ComponentProps<'p'>) {
  return (
    <p
      data-slot="field-description"
      className={cn('text-sm font-normal leading-normal text-muted-foreground', className)}
      {...props}
    />
  );
}

function FieldSeparator({ className, children, ...props }: ComponentProps<'div'>) {
  return (
    <div data-slot="field-separator" className={cn('relative h-5 text-sm', className)} {...props}>
      <div className="absolute inset-x-0 top-1/2 h-px bg-border" />
      {children ? (
        <span className="relative mx-auto block w-fit bg-card px-2 text-muted-foreground">
          {children}
        </span>
      ) : null}
    </div>
  );
}

export { Field, FieldDescription, FieldGroup, FieldLabel, FieldSeparator };
