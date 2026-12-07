import type { ReactNode } from 'react';

import { StatusIcon, type StatusTone } from '../status-icon';

type AuthPageHeaderProps = {
  icon: ReactNode;
  title: string;
  description?: ReactNode;
  tone?: StatusTone;
};

export function AuthPageHeader({ icon, title, description, tone = 'brand' }: AuthPageHeaderProps) {
  return (
    <div className="flex flex-col items-center gap-3 text-center">
      <StatusIcon tone={tone}>{icon}</StatusIcon>
      <div className="space-y-1">
        <h1 className="text-xl font-semibold">{title}</h1>
        {description ? <p className="text-sm text-muted-foreground">{description}</p> : null}
      </div>
    </div>
  );
}
