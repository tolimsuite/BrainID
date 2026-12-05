import { forwardRef, useState, type ComponentProps } from 'react';

import { EyeIcon, EyeOffIcon } from 'lucide-react';

import { cn } from 'cn';

import { Button } from './ui/button';
import { Input } from './ui/input';

type PasswordInputProps = ComponentProps<typeof Input> & {
  showPasswordLabel?: string;
  hidePasswordLabel?: string;
  wrapperClassName?: string;
};

export const PasswordInput = forwardRef<HTMLInputElement, PasswordInputProps>(
  function PasswordInput(
    {
      className,
      wrapperClassName,
      showPasswordLabel = 'Show password',
      hidePasswordLabel = 'Hide password',
      disabled,
      ...props
    },
    ref
  ) {
    const [visible, setVisible] = useState(false);
    const label = visible ? hidePasswordLabel : showPasswordLabel;

    return (
      <div className={cn('relative', wrapperClassName)}>
        <Input
          {...props}
          ref={ref}
          type={visible ? 'text' : 'password'}
          disabled={disabled}
          className={cn('pr-9', className)}
        />
        <Button
          type="button"
          variant="ghost"
          size="icon-sm"
          className="absolute top-1/2 right-0.5 -translate-y-1/2 text-muted-foreground hover:text-foreground"
          aria-label={label}
          title={label}
          aria-pressed={visible}
          disabled={disabled}
          onClick={() => setVisible((value) => !value)}
        >
          {visible ? <EyeOffIcon className="size-4" /> : <EyeIcon className="size-4" />}
        </Button>
      </div>
    );
  }
);
