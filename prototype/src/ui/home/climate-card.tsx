import { clsx } from "clsx";
import { Icon } from "@iconify/react";
import { useState } from "react";
import { HU_HOME_BAR_H_PX } from "@/constants/hu-display";

type ClimateButtonProps = {
  iconName: string;
  label: string;
  levelNames: readonly string[];
  dataArea?: string;
};

const CLIMATE_BUTTONS: ClimateButtonProps[] = [
  {
    iconName: "material-symbols:car-fan-low-right-rounded",
    label: "Gió chân",
    levelNames: ["tắt", "bật"],
    dataArea: "home-zone-a4-foot",
  },
  {
    iconName: "material-symbols:car-fan-mid-right-rounded",
    label: "Gió mặt",
    levelNames: ["tắt", "bật"],
    dataArea: "home-zone-a4-face",
  },
  {
    iconName: "material-symbols:seat-cool-left-rounded",
    label: "Làm mát ghế tài",
    levelNames: ["tắt", "cao", "vừa", "thấp"],
    dataArea: "home-zone-a4-seat-driver",
  },
  {
    iconName: "material-symbols:seat-cool-right-rounded",
    label: "Làm mát ghế phụ",
    levelNames: ["tắt", "cao", "vừa", "thấp"],
    dataArea: "home-zone-a4-seat-passenger",
  },
];

function ClimateButton({ iconName, label, levelNames, dataArea }: ClimateButtonProps) {
  const [level, setLevel] = useState(0);
  const on = level > 0;
  const litSegments = levelNames.length - level;

  return (
    <button
      type="button"
      aria-label={`${label} ${levelNames[level]}`}
      aria-pressed={levelNames.length === 2 ? on : undefined}
      data-area={dataArea}
      onClick={() => setLevel((prev) => (prev + 1) % levelNames.length)}
      className={clsx(
        "flex h-full min-w-0 flex-1 flex-col items-center justify-center gap-2 rounded-hu-tile border transition-colors duration-150 ease-out",
        on
          ? "border-glass-tint-border bg-glass-tint text-accent-primary-ink"
          : "border-transparent text-glass-muted hover:bg-glass-hover hover:text-glass-ink",
      )}
    >
      <Icon icon={iconName} width={48} height={48} aria-hidden />
      <span className="flex h-1 items-center gap-1" aria-hidden>
        {Array.from({ length: levelNames.length - 1 }, (_, index) => (
          <span
            key={index}
            className={clsx(
              "h-1 w-4 rounded-full",
              index < litSegments ? "bg-current" : "bg-glass-inset",
            )}
          />
        ))}
      </span>
    </button>
  );
}

export function ClimateCard({ dataArea }: { dataArea?: string }) {
  return (
    <section
      className="flex min-h-0 flex-1 flex-col rounded-hu-panel bg-glass-surface shadow-glass backdrop-blur-xl"
      style={{ minHeight: HU_HOME_BAR_H_PX, padding: 24 }}
      data-area={dataArea}
    >
      <h2 className="mb-3 flex items-center gap-2 text-micro text-glass-muted">
        {/*<Icon
          icon="material-symbols:heat-pump-outline"
          width={18}
          height={18}
          aria-hidden
          className="text-glass-faint"
        />*/}
        Điều hòa
      </h2>
      <div className="flex min-h-0 flex-1 items-stretch" style={{ gap: 16 }}>
        {CLIMATE_BUTTONS.map((button) => (
          <ClimateButton key={button.label} {...button} />
        ))}
      </div>
    </section>
  );
}
