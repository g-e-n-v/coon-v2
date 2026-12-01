import { clsx } from "clsx";
import { Icon } from "@iconify/react";
import { useEffect, useState } from "react";
import { HU_HOME_MEDIA_H_PX } from "@/constants/hu-display";

const SONG = { title: "Nếu Lúc Đó Em Đi Qua Phố Này", artist: "Thịnh Suy" };
const DURATION_S = 225;

function formatTime(totalSeconds: number) {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes}:${String(seconds).padStart(2, "0")}`;
}

function TransportButton({ iconName, label }: { iconName: string; label: string }) {
  return (
    <button
      type="button"
      aria-label={label}
      className="flex h-18 w-18 items-center justify-center rounded-full text-glass-muted transition-colors duration-150 ease-out hover:bg-glass-hover hover:text-glass-ink"
    >
      <Icon icon={iconName} width={32} height={32} aria-hidden />
    </button>
  );
}

export function MediaCard({ dataArea }: { dataArea?: string }) {
  const [playing, setPlaying] = useState(true);
  const [elapsed, setElapsed] = useState(84);

  useEffect(() => {
    if (!playing) return undefined;
    const timer = setInterval(() => setElapsed((s) => (s + 1) % DURATION_S), 1000);
    return () => clearInterval(timer);
  }, [playing]);

  const progress = (elapsed / DURATION_S) * 100;

  return (
    <section
      className="flex shrink-0 items-center rounded-hu-panel bg-glass-surface shadow-glass backdrop-blur-xl"
      style={{ height: HU_HOME_MEDIA_H_PX, padding: 24, gap: 16 }}
      data-area={dataArea}
    >
      <div aria-hidden className="h-30 w-30 shrink-0 rounded-hu-pill border border-glass-inset bg-glass-tint" />
      <div className="flex min-w-0 flex-1 flex-col justify-center" style={{ gap: 8 }}>
        <span className="truncate text-caption text-glass-ink">{SONG.title}</span>
        <span className="truncate text-micro text-glass-muted">{SONG.artist}</span>
        <div className="mt-2 flex items-center" style={{ gap: 8 }}>
          <span className="font-num text-micro leading-none text-glass-muted">
            {formatTime(elapsed)}
          </span>
          <span className="h-1 min-w-0 flex-1 overflow-hidden rounded-full bg-glass-inset">
            <span
              className="block h-full rounded-full bg-accent-primary-ink transition-[width] duration-1000 ease-linear"
              style={{ width: `${progress}%` }}
            />
          </span>
          <span className="font-num text-micro leading-none text-glass-faint">
            {formatTime(DURATION_S)}
          </span>
        </div>
      </div>
      <div className="flex shrink-0 items-center" style={{ gap: 16 }}>
        <TransportButton iconName="solar:skip-previous-bold" label="Bài trước" />
        <button
          type="button"
          aria-label={playing ? "Tạm dừng" : "Phát"}
          aria-pressed={playing}
          onClick={() => setPlaying(!playing)}
          className={clsx(
            "flex h-18 w-18 items-center justify-center rounded-full border transition-colors duration-150 ease-out",
            playing
              ? "border-glass-tint-border bg-glass-tint text-accent-primary-ink"
              : "border-transparent text-accent-primary-ink hover:bg-glass-hover",
          )}
        >
          <Icon icon={playing ? "solar:pause-bold" : "solar:play-bold"} width={32} height={32} aria-hidden />
        </button>
        <TransportButton iconName="solar:skip-next-bold" label="Bài sau" />
      </div>
    </section>
  );
}
