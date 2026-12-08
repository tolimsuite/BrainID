import { ChevronDownIcon, Tick02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import {
  Select as SelectPrimitive,
  SelectContent,
  SelectItem,
  SelectItemIndicator,
  SelectTrigger,
  SelectValue
} from "@ui-sdk/react/select";
import { cn } from "cn";

export interface SelectOption {
  disabled?: boolean;
  label: string;
  value: string;
}

interface SelectProps {
  ariaLabel: string;
  className?: string;
  disabled?: boolean;
  id?: string;
  onValueChange: (value: string) => void;
  options: readonly SelectOption[];
  placeholder?: string;
  value: string;
}

function Select({
  ariaLabel,
  className,
  disabled,
  id,
  onValueChange,
  options,
  placeholder,
  value
}: Readonly<SelectProps>) {
  return (
    <SelectPrimitive
      items={options.map((option) => ({ label: option.label, value: option.value }))}
      value={value}
      onValueChange={(next) => {
        if (next !== null) {
          onValueChange(next);
        }
      }}
    >
      <SelectTrigger
        aria-label={ariaLabel}
        className={cn(
          "flex h-9 w-full min-w-0 cursor-pointer items-center justify-between gap-2 rounded-md border border-input bg-transparent px-2.5 py-1 text-left text-sm shadow-xs transition-[color,box-shadow] outline-none select-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 data-[disabled]:pointer-events-none data-[disabled]:cursor-not-allowed data-[disabled]:opacity-50 data-[placeholder]:text-muted-foreground dark:bg-input/30",
          className
        )}
        disabled={disabled}
        id={id}
      >
        <SelectValue className="min-w-0 flex-1 truncate" placeholder={placeholder} />
        <HugeiconsIcon
          className="shrink-0 text-muted-foreground"
          icon={ChevronDownIcon}
          size={16}
          strokeWidth={1.8}
        />
      </SelectTrigger>
      <SelectContent className="z-50 max-h-72 w-[var(--anchor-width)] overflow-y-auto rounded-lg border border-border bg-popover p-1 text-popover-foreground shadow-lg">
        {options.map((option) => (
          <SelectItem
            className="relative flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 text-sm outline-none select-none data-[disabled]:pointer-events-none data-[disabled]:opacity-50 data-[highlighted]:bg-accent data-[highlighted]:text-accent-foreground"
            disabled={option.disabled}
            key={option.value}
            value={option.value}
          >
            <span className="min-w-0 flex-1 truncate">{option.label}</span>
            <SelectItemIndicator>
              <HugeiconsIcon
                className="size-3.5 text-primary"
                icon={Tick02Icon}
                size={14}
                strokeWidth={2}
              />
            </SelectItemIndicator>
          </SelectItem>
        ))}
      </SelectContent>
    </SelectPrimitive>
  );
}

export { Select };