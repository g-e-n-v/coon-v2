import { Icon } from "@iconify/react";
import { clsx } from "clsx";
import { useState } from "react";
import { HU_HOME_PICKER_ROW_H_PX } from "@/constants/hu-display";

type SegmentedPickerOption<Value extends string> = {
  value: Value;
  label: string;
  icon?: string;
};

type SegmentedPickerProps<Value extends string> = {
  label: string;
  icon?: string;
  options: readonly SegmentedPickerOption<Value>[];
  value: Value;
  onChange: (value: Value) => void;
  dataArea?: string;
  toneByValue?: Partial<Record<Value, string>>;
};

const DEFAULT_ACTIVE_TONE = "text-accent-primary-ink";
const CELL_INSET_PX = 4;

export function SegmentedPicker<Value extends string>({
  label,
  icon,
  options,
  value,
  onChange,
  dataArea,
  toneByValue,
}: SegmentedPickerProps<Value>) {
  const [hoveredIndex, setHoveredIndex] = useState(-1);
  const selectedIndex = Math.max(
    options.findIndex((option) => option.value === value),
    0,
  );
  const cellWidth = `calc((100% - ${CELL_INSET_PX * 2}px) / ${options.length})`;
  const cellStyle = {
    top: CELL_INSET_PX,
    bottom: CELL_INSET_PX,
    left: CELL_INSET_PX,
    width: cellWidth,
    borderRadius: `calc(var(--radius-hu-pill) - ${CELL_INSET_PX}px)`,
  };

  return (
    <section className="flex shrink-0 flex-col" data-area={dataArea}>
      <h2 className="mb-2 flex items-center gap-2 text-micro text-glass-muted">
      {icon && (
      <Icon icon={icon} width={18} height={18} aria-hidden className="text-glass-faint" />
      )}
        {label}
      </h2>
      <div
        role="radiogroup"
        aria-label={label}
        className="relative flex items-stretch"
        style={{ height: HU_HOME_PICKER_ROW_H_PX }}
        onMouseLeave={() => setHoveredIndex(-1)}
      >
        <div aria-hidden className="absolute inset-0 rounded-hu-pill bg-glass-inset" />
        {options.map((option, index) => (
          <div
            key={`hover-${option.value}`}
            aria-hidden
            className={clsx(
              "pointer-events-none absolute transition-colors duration-150",
              hoveredIndex === index && index !== selectedIndex
                ? "bg-glass-hover"
                : "bg-transparent",
            )}
            style={{ ...cellStyle, transform: `translateX(${index * 100}%)` }}
          />
        ))}
        <div
          aria-hidden
          className="pointer-events-none absolute border border-glass-inset bg-glass-surface-strong shadow-glass transition-transform duration-200 ease-out will-change-transform"
          style={{ ...cellStyle, transform: `translateX(${selectedIndex * 100}%)` }}
        />
        {options.map((option, index) => {
          const selected = option.value === value;
          return (
            <button
              key={option.value}
              type="button"
              role="radio"
              aria-checked={selected}
              onClick={() => onChange(option.value)}
              onMouseEnter={() => setHoveredIndex(index)}
              className={clsx(
                "relative z-10 flex min-w-0 flex-1 items-center justify-center gap-2 rounded-hu-pill text-micro transition-colors duration-150 ease-out",
                selected
                  ? (toneByValue?.[option.value] ?? DEFAULT_ACTIVE_TONE)
                  : "text-glass-ink/70 hover:text-glass-ink",
              )}
            >
              {option.icon && <Icon icon={option.icon} width={20} height={20} aria-hidden />}
              <span className="truncate">{option.label}</span>
            </button>
          );
        })}
      </div>
    </section>
  );
}
