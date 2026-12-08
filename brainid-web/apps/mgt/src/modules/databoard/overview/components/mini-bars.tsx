import { cn } from "@brainid/share-ui";

interface MiniBarsProps {
  className?: string;
  values: number[];
}

export function MiniBars({ className, values }: Readonly<MiniBarsProps>) {
  const max = Math.max(...values, 1);

  return (
    <div aria-hidden="true" className={cn("flex h-10 items-end gap-1", className)}>
      {values.map((value, index) => (
        <span
          className={cn(
            "flex-1 rounded-sm",
            index === values.length - 1 ? "bg-primary" : "bg-primary/20"
          )}
          key={index}
          style={{ height: `${Math.max((value / max) * 100, 8)}%` }}
        />
      ))}
    </div>
  );
}