import { clsx } from "clsx";
import { Icon } from "@iconify/react";
import { useState, type ReactNode } from "react";
import { TileIcon } from "@/ui/home/tile-icon";

type ToggleTileProps = {
  label: string;
  icon?: string;
  iconName?: string;
  activeIconName?: string;
  tone?: "accent" | "warning";
  dataArea?: string;
  defaultOn?: boolean;
  children?: ReactNode;
};

const ACTIVE_TILE = {
  accent: "border-glass-tint-border bg-glass-tint text-accent-primary-ink",
  warning: "border-warning-tint-border bg-warning-tint text-warning-ink",
} as const;

export function ToggleTile({
  label,
  icon,
  iconName,
  activeIconName,
  tone = "accent",
  dataArea,
  defaultOn = false,
  children,
}: ToggleTileProps) {
  const [on, setOn] = useState(defaultOn);
  const iconClass = on ? undefined : "text-glass-muted";

  return (
    <button
      type="button"
      aria-pressed={on}
      data-area={dataArea}
      onClick={() => setOn(!on)}
      className={clsx(
        "flex h-full w-full flex-col justify-between rounded-hu-tile border p-4 text-left shadow-glass backdrop-blur-xl transition-colors duration-150 ease-out",
        on ? ACTIVE_TILE[tone] : "border-transparent bg-glass-surface hover:bg-glass-hover",
      )}
    >
      {iconName ? (
        <Icon
          icon={on && activeIconName ? activeIconName : iconName}
          width={48}
          height={48}
          aria-hidden
          className={iconClass}
        />
      ) : icon ? (
        <TileIcon src={icon} className={iconClass} />
      ) : null}
      <span
        className={clsx(
          "flex min-h-12 flex-col justify-end text-micro leading-tight",
          on ? undefined : "text-glass-ink",
        )}
      >
        {label}
        {children}
      </span>
    </button>
  );
}
