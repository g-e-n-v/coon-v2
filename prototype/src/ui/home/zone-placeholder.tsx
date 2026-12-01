import type { ReactNode } from "react";

type ZonePlaceholderProps = {
  code: string;
  name: string;
  size: string;
  height: number;
  width?: number;
  children?: ReactNode;
};

export function ZonePlaceholder({ code, name, size, height, width, children }: ZonePlaceholderProps) {
  return (
    <section
      className="relative flex shrink-0 flex-col rounded-hu-panel bg-glass-surface shadow-glass backdrop-blur-xl"
      style={{ height, width }}
      data-area={`home-zone-${code.toLowerCase()}`}
    >
      <header className="absolute top-4 left-6 z-10 flex items-baseline" style={{ gap: 12 }}>
        <span className="font-mono text-micro text-glass-faint">{code}</span>
        <span className="text-micro text-glass-muted">{name}</span>
        <span className="ml-1 font-mono text-micro text-glass-faint">{size}</span>
      </header>
      {children ? <div className="flex min-h-0 flex-1">{children}</div> : null}
    </section>
  );
}
