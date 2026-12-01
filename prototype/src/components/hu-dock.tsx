import { HU_DOCK_HEIGHT_PX } from "../constants/hu-display";

export function HuDock() {
  return (
    <div
      className="flex items-center justify-center bg-glass-surface backdrop-blur-xl"
      style={{ height: HU_DOCK_HEIGHT_PX }}
    >
      <p className="text-hu-note text-glass-muted">
        Flyme Auto system dock - app chỉ render phía trên (112px)
      </p>
    </div>
  );
}
