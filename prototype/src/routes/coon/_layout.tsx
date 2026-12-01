import { CanvasFooter } from "@/components/canvas-footer";
import { HuGridOverlay } from "@/components/hu-grid-overlay";
import { Toolbar } from "@/components/toolbar";
import { HU_HEIGHT_PX, HU_WIDTH_PX } from "@/constants/hu-display";
import { useZoom } from "@/hooks/use-zoom";
import { createFileRoute, Outlet } from "@tanstack/react-router";
import { useState } from "react";

export const Route = createFileRoute("/coon")({
  component: CanvasLayout,
});

function CanvasLayout() {
  const { viewportRef, zoom, scale, devicePixelRatio, zoomIn, zoomOut, fit, actualSize } =
    useZoom();

  const [showGrid, setShowGrid] = useState(false);
  const stagePx = zoom * scale;

  return (
    <div className="flex h-screen flex-col overflow-hidden bg-canvas text-fog-100">
      <Toolbar
        zoom={zoom}
        onZoomIn={zoomIn}
        onZoomOut={zoomOut}
        onFit={fit}
        onActualSize={actualSize}
        showGrid={showGrid}
        onToggleGrid={() => setShowGrid((prev) => !prev)}
      />
      <main
        ref={viewportRef}
        className="flex min-h-0 flex-1 overflow-auto bg-canvas p-4"
        style={{
          backgroundImage: "radial-gradient(var(--color-canvas-dot) 1px, var(--color-canvas) 1px)",
          backgroundSize: "24px 24px",
        }}
      >
        <div
          className="m-auto shrink-0 overflow-hidden outline outline-fog-500 shadow-stage"
          style={{ width: HU_WIDTH_PX * stagePx, height: HU_HEIGHT_PX * stagePx }}
        >
          <div style={{ width: HU_WIDTH_PX * stagePx, height: HU_HEIGHT_PX * stagePx }}>
            <div
              className="relative origin-top-left"
              style={{ width: HU_WIDTH_PX, height: HU_HEIGHT_PX, transform: `scale(${stagePx})` }}
            >
              <Outlet />
              {showGrid && <HuGridOverlay />}
            </div>
          </div>
        </div>
      </main>
      <CanvasFooter scale={scale} devicePixelRatio={devicePixelRatio} />
    </div>
  );
}
