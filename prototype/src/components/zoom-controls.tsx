import { Icon } from "@iconify/react";

const buttonClass =
  "flex h-8 min-w-8 cursor-pointer items-center justify-center rounded-md bg-night-700 px-2 text-tool-xs font-medium text-fog-200 hover:bg-night-600 active:bg-night-500";

interface ZoomControlsProps {
  zoom: number;
  onZoomIn: () => void;
  onZoomOut: () => void;
  onFit: () => void;
  onActualSize: () => void;
}

export function ZoomControls({
  zoom,
  onZoomIn,
  onZoomOut,
  onFit,
  onActualSize,
}: ZoomControlsProps) {
  return (
    <div className="flex items-center gap-1.5">
      <button className={buttonClass} onClick={onZoomOut} aria-label="Zoom out">
        <Icon icon="solar:magnifier-zoom-out-linear" width={16} height={16} />
      </button>
      <span className="w-11 text-center font-mono text-tool-xs text-fog-300">
        {Math.round(zoom * 100)}%
      </span>
      <button className={buttonClass} onClick={onZoomIn} aria-label="Zoom in">
        <Icon icon="solar:magnifier-zoom-in-linear" width={16} height={16} />
      </button>
      <button className={buttonClass} onClick={onFit}>
        Fit
      </button>
      <button className={buttonClass} onClick={onActualSize}>
        100%
      </button>
    </div>
  );
}
