import { cn } from "cn";

interface SiteLogoProps {
  alt: string;
  className?: string;
  imageClassName?: string;
  label?: string;
  labelClassName?: string;
  src?: string;
}

function SiteLogo({
  alt,
  className,
  imageClassName,
  label,
  labelClassName,
  src = "/ui-assets/BrainID.svg"
}: SiteLogoProps) {
  return (
    <span className={cn("inline-flex items-center gap-2.5", className)}>
      <img alt={alt} className={cn("size-9 shrink-0", imageClassName)} src={src} />
      {label ? (
        <span className={cn("text-2xl font-bold tracking-tight text-foreground", labelClassName)}>
          {label}
        </span>
      ) : null}
    </span>
  );
}

export { SiteLogo };