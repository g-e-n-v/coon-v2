import { Icon } from "@iconify/react";
import { useHuTheme, type HuThemeMode } from "@/ui/hu-theme";

type ThemeToggleTileProps = {
  dataArea?: string;
};

const MODE_LABEL: Record<HuThemeMode, string> = {
  light: "Sáng",
  dark: "Tối",
  auto: "Tự động",
};

const MODE_ICON: Record<HuThemeMode, string> = {
  light: "material-symbols-light:wb-sunny-outline-rounded",
  dark: "material-symbols-light:dark-mode-outline-rounded",
  auto: "material-symbols-light:brightness-auto-outline-rounded",
};

export function ThemeToggleTile({ dataArea }: ThemeToggleTileProps) {
  const { mode, cycleMode } = useHuTheme();

  return (
    <button
      type="button"
      aria-label={`Giao diện ${MODE_LABEL[mode]}, bấm để đổi`}
      data-area={dataArea}
      onClick={cycleMode}
      className="relative flex h-full w-full flex-col justify-between rounded-hu-tile border border-transparent bg-glass-surface p-4 text-left shadow-glass backdrop-blur-xl transition-colors duration-150 ease-out hover:bg-glass-hover"
    >
      <Icon
        icon={MODE_ICON[mode]}
        width={48}
        height={48}
        aria-hidden
        className="text-glass-muted"
      />
      <span className="flex min-h-12 flex-col justify-end text-micro leading-tight text-glass-ink">
        Giao diện
      </span>
    </button>
  );
}
