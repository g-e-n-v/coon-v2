import type { ReactNode } from "react";
import { HU_HEIGHT_PX, HU_WIDTH_PX } from "../constants/hu-display";
import { clsx } from "clsx";
import { HuDock } from "./hu-dock";
import { SideRail } from "../ui/side-rail";
import { HuThemeProvider, useHuTheme } from "../ui/hu-theme";

function StageSurface({ children }: { children?: ReactNode }) {
  const { theme } = useHuTheme();
  const isNight = theme === "night";

  return (
    <div
      className={clsx("relative isolate flex flex-col text-glass-ink", isNight && "dark")}
      style={{
        width: HU_WIDTH_PX,
        height: HU_HEIGHT_PX,
      }}
    >
      <div
        aria-hidden
        className="absolute inset-0 -z-10 transition-opacity duration-300 ease-out"
        style={{ backgroundImage: "var(--bg-stage-day)", opacity: isNight ? 0 : 1 }}
      />
      <div
        aria-hidden
        className="absolute inset-0 -z-10 transition-opacity duration-300 ease-out"
        style={{ backgroundImage: "var(--bg-stage-night)", opacity: isNight ? 1 : 0 }}
      />
      <div className="flex min-h-0 flex-1" data-area="content">
        <SideRail />
        <div className="flex min-h-0 flex-1 flex-col">
          <div className="min-h-0 flex-1" data-area="pane">
            {children}
          </div>
        </div>
      </div>
      <HuDock />
    </div>
  );
}

export function HuStage({ children }: { children?: ReactNode }) {
  return (
    <HuThemeProvider>
      <StageSurface>{children}</StageSurface>
    </HuThemeProvider>
  );
}
