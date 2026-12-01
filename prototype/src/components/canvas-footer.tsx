import { HU_DOCK_HEIGHT_PX, HU_HEIGHT_PX, HU_WIDTH_PX } from "../constants/hu-display";
import { HU_SIDE_RAIL_WIDTH_PX } from "../ui/side-rail";

interface CanvasFooterProps {
  scale: number;
  devicePixelRatio: number;
}

export function CanvasFooter({ scale, devicePixelRatio }: CanvasFooterProps) {
  const railW = HU_SIDE_RAIL_WIDTH_PX;
  const railH = HU_HEIGHT_PX - HU_DOCK_HEIGHT_PX;
  const paneW = HU_WIDTH_PX - railW;
  const paneH = railH;
  return (
    <footer className="shrink-0 overflow-hidden border-t border-night-600 bg-night-850 px-4 py-2 font-mono text-tool-2xs whitespace-nowrap text-fog-400">
      {HU_WIDTH_PX}×{HU_HEIGHT_PX} (viền 2px tooling) · dock {HU_DOCK_HEIGHT_PX} · rail {railW}×
      {railH} · pane {paneW}×{paneH} · 1 HU px ≈ {scale.toFixed(3)} css px (Mac 254 ppi ÷ {devicePixelRatio}×)
    </footer>
  );
}
