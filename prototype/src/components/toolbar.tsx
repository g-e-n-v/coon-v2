import { HU_DIAGONAL_IN, HU_DENSITY_DP, HU_HEIGHT_PX, HU_WIDTH_PX } from "../constants/hu-display";
import { GRID_COLUMNS, GRID_GUTTER_PX, GRID_PADDING_X_PX, GRID_TRACK_PX } from "./hu-grid-overlay";
import { ZoomControls } from "./zoom-controls";

const buttonClass =
  "flex h-8 min-w-8 cursor-pointer items-center justify-center rounded-md bg-night-700 px-2 text-tool-xs font-medium text-fog-200 hover:bg-night-600 active:bg-night-500";
const buttonActiveClass =
  "flex h-8 min-w-8 cursor-pointer items-center justify-center rounded-md bg-accent-azure-900 px-2 text-tool-xs font-medium text-accent-azure-300 hover:bg-accent-azure-800 active:bg-accent-azure-700";

interface ToolbarProps {
  zoom: number;
  onZoomIn: () => void;
  onZoomOut: () => void;
  onFit: () => void;
  onActualSize: () => void;
  showGrid: boolean;
  onToggleGrid: () => void;
}

export function Toolbar({
  zoom,
  onZoomIn,
  onZoomOut,
  onFit,
  onActualSize,
  showGrid,
  onToggleGrid,
}: ToolbarProps) {
  return (
    <header className="flex h-14 shrink-0 items-center justify-between gap-4 border-b border-night-600 bg-night-850 px-4">
      <div className="flex min-w-0 items-baseline gap-4">
        <h1 className="whitespace-nowrap text-tool-sm font-bold text-fog-100">Coon Prototype</h1>
        <p className="whitespace-nowrap font-mono text-tool-xs text-fog-400">
          IHU689G · {HU_DIAGONAL_IN}&quot; · {HU_WIDTH_PX}×{HU_HEIGHT_PX} · {HU_DENSITY_DP}dpi (1px
          = 1dp)
        </p>
      </div>
      <div className="flex items-center gap-1.5">
        <button
          className={showGrid ? buttonActiveClass : buttonClass}
          onClick={onToggleGrid}
          title={`Lưới ${GRID_COLUMNS} cột × ≈${GRID_TRACK_PX}px · gutter ${GRID_GUTTER_PX}px · padding ${GRID_PADDING_X_PX}px (phím G)`}
        >
          Show grid
        </button>
        <div className="h-5 w-px bg-night-600" />
        <ZoomControls
          zoom={zoom}
          onZoomIn={onZoomIn}
          onZoomOut={onZoomOut}
          onFit={onFit}
          onActualSize={onActualSize}
        />
      </div>
    </header>
  );
}
