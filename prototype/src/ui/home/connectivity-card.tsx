import { clsx } from "clsx";
import { Icon } from "@iconify/react";
import { useState } from "react";
import { HU_HOME_CONNECTIVITY_H_PX } from "@/constants/hu-display";

const KINDS = ["connected", "disconnected", "off"] as const;
type ConnectivityKind = (typeof KINDS)[number];

const MUTED_VALUE: Record<Exclude<ConnectivityKind, "connected">, string> = {
  disconnected: "Chưa kết nối",
  off: "Đã tắt",
};

type ConnectivityCardProps = {
  label: string;
  iconName: string;
  offIconName?: string;
  kinds?: readonly ConnectivityKind[];
  defaultKind?: ConnectivityKind;
  connectedName: string;
  connectedSub?: string;
  dataArea?: string;
};

export function ConnectivityCard({
  label,
  iconName,
  offIconName,
  kinds = KINDS,
  defaultKind = "connected",
  connectedName,
  connectedSub,
  dataArea,
}: ConnectivityCardProps) {
  const [kind, setKind] = useState<ConnectivityKind>(defaultKind);
  const next = () => setKind(kinds[(kinds.indexOf(kind) + 1) % kinds.length]);

  const muted = kind !== "connected";
  const value = kind === "connected" ? connectedName : MUTED_VALUE[kind];

  return (
    <button
      type="button"
      aria-label={`${label} ${value}`}
      data-area={dataArea}
      onClick={next}
      className="flex w-full items-center rounded-hu-tile border border-transparent bg-glass-surface p-4 text-left shadow-glass backdrop-blur-xl transition-colors duration-150 ease-out hover:bg-glass-hover"
      style={{ height: HU_HOME_CONNECTIVITY_H_PX }}
    >
      <Icon
        icon={kind === "off" && offIconName ? offIconName : iconName}
        width={48}
        height={48}
        aria-hidden
        className={clsx("shrink-0", muted ? "text-glass-muted" : "text-accent-primary-ink")}
      />
      <span className="ml-4 flex min-w-0 flex-col">
        <span className={clsx("truncate text-caption", muted ? "text-glass-muted" : "text-glass-ink")}>
          {value}
        </span>
        {kind === "connected" && connectedSub ? (
          <span className="truncate font-num text-micro text-glass-muted">{connectedSub}</span>
        ) : null}
      </span>
    </button>
  );
}
