import type * as React from 'react';
import { cva, type VariantProps } from 'class-variance-authority';

import { cn } from 'cn';

import { Badge } from './ui/badge';

const statusBadgeVariants = cva('border-transparent', {
  variants: {
    tone: {
      neutral: 'bg-muted text-muted-foreground',
      success: 'bg-success/12 text-foreground',
      warning: 'bg-warning/15 text-warning-foreground dark:text-warning',
      danger: 'bg-destructive/10 text-foreground',
      info: 'bg-info/12 text-foreground'
    }
  },
  defaultVariants: {
    tone: 'neutral'
  }
});

type StatusBadgeProps = React.ComponentProps<typeof Badge> &
  VariantProps<typeof statusBadgeVariants>;

export function StatusBadge({ className, tone = 'neutral', ...props }: StatusBadgeProps) {
  return (
    <Badge
      variant="outline"
      data-tone={tone}
      className={cn(statusBadgeVariants({ tone }), className)}
      {...props}
    />
  );
}

export { statusBadgeVariants };
