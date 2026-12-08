import { cn } from "@brainid/share-ui";

export interface TabGroupOption<T extends string> {
  key: T;
  label: string;
}

interface TabGroupProps<T extends string> {
  ariaLabel: string;
  className?: string;
  onChange: (value: T) => void;
  options: readonly TabGroupOption<T>[];
  value: T;
}

export function TabGroup<T extends string>({
  ariaLabel,
  className,
  onChange,
  options,
  value
}: Readonly<TabGroupProps<T>>) {
  return (
    <div
      aria-label={ariaLabel}
      className={cn("flex items-center gap-1 rounded-lg bg-muted p-1 text-xs", className)}
      role="group"
    >
      {options.map((option) => (
        <button
          aria-pressed={option.key === value}
          className={
            option.key === value
              ? "rounded-md bg-card px-2.5 py-1 font-medium text-foreground shadow-sm"
              : "rounded-md px-2.5 py-1 font-medium text-muted-foreground hover:text-foreground"
          }
          key={option.key}
          type="button"
          onClick={() => onChange(option.key)}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}