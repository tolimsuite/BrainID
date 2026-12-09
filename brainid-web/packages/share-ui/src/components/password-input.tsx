import { Button } from "./ui/button";
import { Input } from "./ui/input";
import { useId, useState } from "react";

interface PasswordInputProps {
  ariaLabel: string;
  autoComplete?: string;
  hideLabel: string;
  id?: string;
  onChange: (value: string) => void;
  placeholder: string;
  showLabel: string;
  value: string;
}

export function PasswordInput({
  ariaLabel,
  autoComplete = "new-password",
  hideLabel,
  id,
  onChange,
  placeholder,
  showLabel,
  value
}: Readonly<PasswordInputProps>) {
  const generatedId = useId();
  const [visible, setVisible] = useState(false);

  return (
    <div className="relative">
      <Input
        aria-label={ariaLabel}
        autoComplete={autoComplete}
        className="h-11 rounded-lg bg-transparent px-3.5 pr-11 text-base md:text-base"
        id={id ?? generatedId}
        placeholder={placeholder}
        type={visible ? "text" : "password"}
        value={value}
        onChange={(event) => onChange(event.target.value)}
      />
      <Button
        aria-label={visible ? hideLabel : showLabel}
        aria-pressed={visible}
        className="absolute top-1/2 right-1.5 -translate-y-1/2 text-muted-foreground"
        size="icon-sm"
        type="button"
        variant="ghost"
        onClick={() => setVisible((current) => !current)}
      >
        {visible ? <EyeOpenIcon /> : <EyeClosedIcon />}
      </Button>
    </div>
  );
}

function EyeClosedIcon() {
  return (
    <svg
      aria-hidden="true"
      className="size-5"
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeWidth="1.6"
      viewBox="0 0 24 24"
    >
      <path d="M2.5 9.8c2.9 4.2 6 6.2 9.5 6.2s6.6-2 9.5-6.2" />
      <path d="M3.8 13.4 2.2 16.4" />
      <path d="M8.8 15.3 7.8 18.6" />
      <path d="M15.2 15.3 16.2 18.6" />
      <path d="M20.2 13.4 21.8 16.4" />
    </svg>
  );
}

function EyeOpenIcon() {
  return (
    <svg
      aria-hidden="true"
      className="size-5"
      fill="none"
      stroke="currentColor"
      strokeLinecap="round"
      strokeLinejoin="round"
      strokeWidth="1.6"
      viewBox="0 0 24 24"
    >
      <path d="M2.5 12S6 5.8 12 5.8 21.5 12 21.5 12 18 18.2 12 18.2 2.5 12 2.5 12Z" />
      <circle cx="12" cy="12" r="2.8" />
    </svg>
  );
}