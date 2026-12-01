import { useState } from "react";
import { HU_HOME_PROJECTION_H_PX } from "@/constants/hu-display";

type ProjectionTileProps = {
  label: string;
  icon: string;
  dataArea?: string;
};

export function ProjectionTile({ label, icon, dataArea }: ProjectionTileProps) {
  const [connected, setConnected] = useState(false);

  return (
    <button
      type="button"
      aria-label={`${label} ${connected ? "Đã kết nối" : "Chưa kết nối"}`}
      aria-pressed={connected}
      data-area={dataArea}
      onClick={() => setConnected((value) => !value)}
      className="flex min-w-0 flex-1 items-center rounded-hu-tile border border-transparent bg-glass-surface p-6 text-left shadow-glass backdrop-blur-xl transition-colors duration-150 ease-out hover:bg-glass-hover"
      style={{ height: HU_HOME_PROJECTION_H_PX }}
    >
      <img
        src={icon}
        alt=""
        aria-hidden
        draggable={false}
        className="h-12 w-12 shrink-0 object-contain"
        style={connected ? undefined : { filter: "grayscale(1)", opacity: 0.55 }}
      />
      <span className="ml-4 flex min-w-0 flex-col">
        <span className={`truncate text-caption ${connected ? "text-glass-ink" : "text-glass-muted"}`}>{label}</span>
        <span className="truncate text-micro text-glass-muted">
          {connected ? "Đã kết nối" : "Chưa kết nối"}
        </span>
      </span>
    </button>
  );
}
