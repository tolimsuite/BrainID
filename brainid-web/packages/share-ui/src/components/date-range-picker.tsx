import { useState } from 'react';

import { CalendarIcon } from 'lucide-react';
import { cn } from 'cn';

import { Button } from './ui/button';
import { Calendar } from './ui/calendar';
import { Popover, PopoverContent, PopoverTitle, PopoverTrigger } from './ui/popover';

export type DateRangeValue = {
  start: string;
  end: string;
};

export type DateRangePickerProps = {
  value: DateRangeValue | null;
  onChange: (value: DateRangeValue | null) => void;
  placeholder?: string;
  clearLabel?: string;
  title?: string;
  locale?: string;
  className?: string;
};

function formatIsoDate(iso: string, locale?: string): string {
  const [year, month, day] = iso.split('-').map(Number);
  if (!year || !month || !day) {
    return iso;
  }
  return new Intl.DateTimeFormat(locale || undefined, { dateStyle: 'medium' }).format(
    new Date(year, month - 1, day)
  );
}

function DateRangePicker({
  value,
  onChange,
  placeholder = '',
  clearLabel = '',
  title = '',
  locale,
  className
}: DateRangePickerProps) {
  const [open, setOpen] = useState(false);

  const label = value
    ? value.start === value.end
      ? formatIsoDate(value.start, locale)
      : `${formatIsoDate(value.start, locale)} – ${formatIsoDate(value.end, locale)}`
    : placeholder;

  function handleValueChange(next: unknown) {
    if (!Array.isArray(next)) {
      if (next === null) {
        onChange(null);
      }
      return;
    }
    const [start, end] = next;
    if (typeof start === 'string' && typeof end === 'string') {
      onChange({ start, end });
      setOpen(false);
    }
  }

  return (
    <Popover
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
      }}
    >
      <PopoverTrigger
        render={
          <Button
            type="button"
            variant="outline"
            size="sm"
            className={cn('h-8 min-w-60 justify-start gap-2 font-normal', className)}
          />
        }
      >
        <CalendarIcon className="size-3.5 shrink-0 text-muted-foreground" />
        <span className={cn('truncate', !value && 'text-muted-foreground')}>{label}</span>
      </PopoverTrigger>
      <PopoverContent align="start" sideOffset={6} className="w-auto p-0">
        <PopoverTitle className="sr-only">{title || placeholder}</PopoverTitle>
        <Calendar
          mode="range"
          value={value ? [value.start, value.end] : null}
          onValueChange={handleValueChange}
          locale={locale}
          weekdayFormat={locale?.startsWith('zh') ? 'narrow' : undefined}
        />
        <div className="flex justify-end border-t p-1">
          <Button
            type="button"
            variant="ghost"
            size="sm"
            onClick={() => {
              onChange(null);
              setOpen(false);
            }}
          >
            {clearLabel}
          </Button>
        </div>
      </PopoverContent>
    </Popover>
  );
}

export { DateRangePicker };
