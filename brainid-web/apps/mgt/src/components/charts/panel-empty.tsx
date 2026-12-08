

export function PanelEmpty({ message }: Readonly<{ message: string }>) {
  return (
    <div className="flex flex-1 flex-col items-center justify-center gap-2 rounded-lg border border-dashed border-border px-4 py-10 text-center">
      <svg
        aria-hidden="true"
        className="size-5 text-muted-foreground"
        fill="none"
        stroke="currentColor"
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeWidth="1.6"
        viewBox="0 0 24 24"
      >
        <circle cx="12" cy="12" r="8.5" />
        <path d="M12 7.5V12l3 2" />
      </svg>
      <p className="max-w-xs text-xs leading-5 text-muted-foreground">{message}</p>
    </div>
  );
}