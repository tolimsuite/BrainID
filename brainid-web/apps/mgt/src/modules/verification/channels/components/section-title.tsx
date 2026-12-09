export function SectionTitle({ title }: Readonly<{ title: string }>) {
  return (
    <div className="flex items-center gap-3 pt-2">
      <span className="shrink-0 text-sm text-foreground">{title}</span>
      <div className="h-px flex-1 bg-border" />
    </div>
  );
}