import { HU_DOCK_HEIGHT_PX, HU_WIDTH_PX } from "../constants/hu-display";

export const GRID_COLUMNS = 12;
export const GRID_GUTTER_PX = 24;
export const GRID_PADDING_X_PX = 24;
export const GRID_PADDING_Y_PX = 32;

export const GRID_TRACK_PX = Math.round(
  (HU_WIDTH_PX - 2 * GRID_PADDING_X_PX - (GRID_COLUMNS - 1) * GRID_GUTTER_PX) / GRID_COLUMNS,
);

export function HuGridOverlay() {
  return (
    <div
      aria-hidden
      className="pointer-events-none absolute z-1000"
      style={{
        left: 0,
        right: 0,
        top: 0,
        bottom: HU_DOCK_HEIGHT_PX,
        display: "grid",
        gridTemplateColumns: `repeat(${GRID_COLUMNS}, 1fr)`,
        gap: GRID_GUTTER_PX,
        padding: `${GRID_PADDING_Y_PX}px ${GRID_PADDING_X_PX}px`,
      }}
    >
      {Array.from({ length: GRID_COLUMNS }, (_, i) => (
        <div
          key={i}
          className="flex items-start justify-center border-x border-dashed border-overlay-grid/35 bg-overlay-grid/7"
        >
          <span className="mt-1 font-mono text-hu-annotation text-overlay-grid">{i + 1}</span>
        </div>
      ))}
      <p
        className="absolute font-mono text-hu-annotation text-overlay-grid-soft"
        style={{ left: GRID_PADDING_X_PX, bottom: GRID_PADDING_Y_PX - 24 }}
      >
        {GRID_COLUMNS} cột × ≈{GRID_TRACK_PX}px · gutter {GRID_GUTTER_PX}px · padding{" "}
        {GRID_PADDING_X_PX}px · vùng app {HU_WIDTH_PX}×(1080−{HU_DOCK_HEIGHT_PX})
      </p>
    </div>
  );
}
