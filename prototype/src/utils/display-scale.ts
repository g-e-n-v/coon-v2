import { HU_PANEL_PPI } from "../constants/hu-display";
import { MAC_PHYSICAL_PPI } from "../constants/mac-display";

export function cssPxPerInch(devicePixelRatio: number): number {
  return MAC_PHYSICAL_PPI / devicePixelRatio;
}

export function baseScale(devicePixelRatio: number): number {
  return cssPxPerInch(devicePixelRatio) / HU_PANEL_PPI;
}
