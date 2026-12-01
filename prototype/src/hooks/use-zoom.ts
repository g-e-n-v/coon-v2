import { clamp } from "lodash-es";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { HU_HEIGHT_PX, HU_WIDTH_PX } from "../constants/hu-display";
import { baseScale } from "../utils/display-scale";

const MIN_ZOOM = 0.15;
const MAX_ZOOM = 4;
const ZOOM_STEP = 1.1;
const FIT_PADDING = 0.96;

export type ZoomMode = "fit" | "custom";

export function useZoom() {
  const viewportRef = useRef<HTMLElement | null>(null);
  const [viewportSize, setViewportSize] = useState({ width: 0, height: 0 });
  const [zoom, setZoom] = useState(0);
  const [mode, setMode] = useState<ZoomMode>("fit");
  const [devicePixelRatio, setDevicePixelRatio] = useState(() => window.devicePixelRatio || 1);

  useEffect(() => {
    const el = viewportRef.current;
    if (!el) return;
    const observer = new ResizeObserver((entries) => {
      const rect = entries[0].contentRect;
      setViewportSize({ width: rect.width, height: rect.height });
    });
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    const query = window.matchMedia(`(resolution: ${devicePixelRatio}dppx)`);
    const onChange = () => setDevicePixelRatio(window.devicePixelRatio || 1);
    query.addEventListener("change", onChange);
    return () => query.removeEventListener("change", onChange);
  }, [devicePixelRatio]);

  const scale = useMemo(() => baseScale(devicePixelRatio), [devicePixelRatio]);

  const fitZoom = useMemo(() => {
    if (viewportSize.width === 0 || viewportSize.height === 0) return 0;
    const fitWidth = viewportSize.width / (HU_WIDTH_PX * scale);
    const fitHeight = viewportSize.height / (HU_HEIGHT_PX * scale);
    return Math.min(fitWidth, fitHeight) * FIT_PADDING;
  }, [viewportSize, scale]);

  useEffect(() => {
    if (mode === "fit" && fitZoom > 0) setZoom(fitZoom);
  }, [mode, fitZoom]);

  const setCustomZoom = useCallback((next: number) => {
    setMode("custom");
    setZoom(clamp(next, MIN_ZOOM, MAX_ZOOM));
  }, []);

  const zoomIn = useCallback(() => setCustomZoom(zoom * ZOOM_STEP), [zoom, setCustomZoom]);
  const zoomOut = useCallback(() => setCustomZoom(zoom / ZOOM_STEP), [zoom, setCustomZoom]);
  const fit = useCallback(() => setMode("fit"), []);
  const actualSize = useCallback(() => setCustomZoom(1), [setCustomZoom]);

  return { viewportRef, zoom, scale, devicePixelRatio, mode, zoomIn, zoomOut, fit, actualSize };
}
