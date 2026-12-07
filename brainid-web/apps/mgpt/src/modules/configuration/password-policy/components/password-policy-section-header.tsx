import type { LucideIcon } from 'lucide-react';

interface PasswordPolicySectionHeaderProps {
  icon: LucideIcon;
  title: string;
  description: string;
}

export function PasswordPolicySectionHeader({
  icon: Icon,
  title,
  description
}: PasswordPolicySectionHeaderProps) {
  return (
    <div className="mb-4 flex items-center gap-2">
      <span className="grid size-9 place-items-center rounded-lg bg-brand-soft text-brand">
        <Icon className="size-4" />
      </span>
      <div>
        <h2 className="font-heading text-base font-semibold">{title}</h2>
        <p className="text-xs text-muted-foreground">{description}</p>
      </div>
    </div>
  );
}
