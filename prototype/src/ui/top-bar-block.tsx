import { Icon } from "@iconify/react";
import type { ReactNode } from "react";

type TopBarBlockProps = {
  icon?: string;
  iconNode?: ReactNode;
  value: string;
  sub?: string;
  muted?: boolean;
  iconSize?: number;
  onClick: () => void;
};

export function TopBarBlock({
  icon,
  iconNode,
  value,
  sub,
  muted = false,
  iconSize = 40,
  onClick,
}: TopBarBlockProps) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="flex cursor-pointer select-none items-center self-stretch text-left"
      style={{ gap: 12 }}
    >
      {iconNode ?? (
        <Icon
          icon={icon ?? ""}
          width={iconSize}
          height={iconSize}
          className={muted ? "text-fog-500" : "text-fog-100"}
        />
      )}
      <div className="flex flex-col">
        <span
          className={`tabular-nums ${
            muted ? "text-caption text-fog-500" : "text-caption text-fog-100"
          }`}
        >
          {value}
        </span>
        {sub && <span className="text-micro text-fog-300">{sub}</span>}
      </div>
    </button>
  );
}
