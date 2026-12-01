import { Icon } from "@iconify/react";
import { HU_HOME_VEHICLE_CARD_H_PX } from "@/constants/hu-display";
import { useHuTheme } from "@/ui/hu-theme";
import coolrayXrayDay from "@/assets/images/coolray-top-xray-day.png";
import coolrayXrayNight from "@/assets/images/coolray-top-xray-night.png";

const TIRES = [
  { id: "fl", label: "Trước trái", pressure: 240, side: "left", y: 0.24 },
  { id: "fr", label: "Trước phải", pressure: 235, side: "right", y: 0.24 },
  { id: "rl", label: "Sau trái", pressure: 256, side: "left", y: 0.73 },
  { id: "rr", label: "Sau phải", pressure: 233, side: "right", y: 0.73 },
] as const;

const FUEL = { liters: 45, percent: 82 };
const RANGE_KM = 625;
const ODO_KM = 12638;
const AVG_L_PER_100KM = 7.2;

const FUEL_TONE =
  FUEL.percent <= 10
    ? "bg-mode-sport-ink"
    : FUEL.percent <= 20
      ? "bg-warning-ink"
      : "bg-accent-primary-ink";

const fmt = (value: number, fractionDigits = 0) =>
  value.toLocaleString("vi-VN", {
    minimumFractionDigits: fractionDigits,
    maximumFractionDigits: fractionDigits,
  });

const SEGMENTS = 5;

function FuelSegments({ percent }: { percent: number }) {
  const step = 100 / SEGMENTS;

  return (
    <div
      className="mt-2 flex h-2 gap-1 overflow-hidden rounded-full"
      role="progressbar"
      aria-valuenow={percent}
      aria-label={`Mức nhiên liệu ${percent}%`}
    >
      {Array.from({ length: SEGMENTS }, (_, i) => {
        const fill = Math.min(Math.max((percent - i * step) / step, 0), 1);

        return (
          <div
            key={i}
            className="h-full min-w-0 flex-1 overflow-hidden bg-glass-inset"
          >
            <div
              className={`h-full ${FUEL_TONE}`}
              style={{ width: `${fill * 100}%` }}
            />
          </div>
        );
      })}
    </div>
  );
}

function TirePressure({
  label,
  pressure,
  side,
  y,
}: {
  label: string;
  pressure: number;
  side: "left" | "right";
  y: number;
}) {
  return (
    <span
      role="img"
      aria-label={`Áp suất lốp ${label}: ${fmt(pressure, 1)} bar`}
      className={`absolute flex items-center gap-2 ${side === "left" ? "right-full flex-row" : "left-full flex-row-reverse"}`}
      style={{ top: `calc(${y * 100}% - 22px)` }}
    >
      <div className="flex flex-col items-center">
        <span className="text-caption font-normal tabular-nums leading-none text-glass-ink">{pressure}</span>
        <span className="text-micro leading-none text-glass-faint">kPa</span>
      </div>
      <span className="h-px w-4 bg-glass-faint" aria-hidden />
    </span>
  );
}

export function VehicleStatusCard({ dataArea }: { dataArea?: string }) {
  const { theme } = useHuTheme();
  const xray = theme === "night" ? coolrayXrayNight : coolrayXrayDay;

  return (
    <section
      className="flex shrink-0 flex-col rounded-hu-panel bg-glass-surface font-sans shadow-glass backdrop-blur-xl"
      style={{ height: HU_HOME_VEHICLE_CARD_H_PX, padding: 24 }}
      data-area={dataArea}
      aria-label="Trạng thái xe"
    >
      <div className="flex min-h-0 flex-1 items-center justify-center pb-6">
        <div className="relative flex h-full items-center" style={{ aspectRatio: "110 / 195" }}>
          <img
            src={xray}
            alt=""
            aria-hidden
            draggable={false}
            className="h-full w-full select-none object-contain"
          />
          {TIRES.map((tire) => (
            <TirePressure key={tire.id} {...tire} />
          ))}
        </div>
      </div>

      <div className="flex shrink-0 flex-col">
        <div className="flex items-center justify-between" aria-label={`Còn ${RANGE_KM} km`}>
          <Icon
            icon="solar:gas-station-linear"
            width={32}
            height={32}
            aria-hidden
            className="shrink-0 text-glass-muted"
          />
          <span className="text-body font-medium tabular-nums leading-none text-glass-ink">
            {RANGE_KM}
            <span className="text-micro text-glass-muted"> km</span>
          </span>
        </div>

        <FuelSegments percent={FUEL.percent} />

        <div className="mt-4 flex flex-col gap-2">
          <div className="flex items-baseline justify-between">
            <span className="text-micro text-glass-muted">ODO</span>
            <span className="text-caption font-normal tabular-nums text-glass-ink">
              {fmt(ODO_KM)}
              <span className="text-micro text-glass-muted"> km</span>
            </span>
          </div>
          <div className="flex items-baseline justify-between">
            <span className="text-micro text-glass-muted">Tiêu thụ</span>
            <span className="text-caption font-normal tabular-nums text-glass-ink">
              {fmt(AVG_L_PER_100KM, 1)}
              <span className="text-micro text-glass-muted"> L/100km</span>
            </span>
          </div>
        </div>
      </div>
    </section>
  );
}
