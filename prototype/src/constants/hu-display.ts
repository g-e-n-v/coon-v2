export const HU_WIDTH_PX = 1920;
export const HU_HEIGHT_PX = 1080;
export const HU_DENSITY_DP = 160;
export const HU_DIAGONAL_IN = 14.6;
export const HU_DOCK_HEIGHT_PX = 112;
export const HU_TOP_BAR_HEIGHT_PX = 80;
export const HU_RAIL_TILE_SIZE_PX = 76;

const HU_ASPECT_RATIO = Math.hypot(HU_WIDTH_PX, HU_HEIGHT_PX);
export const HU_WIDTH_IN = (HU_DIAGONAL_IN * HU_WIDTH_PX) / HU_ASPECT_RATIO;
export const HU_HEIGHT_IN = (HU_DIAGONAL_IN * HU_HEIGHT_PX) / HU_ASPECT_RATIO;
export const HU_PANEL_PPI = HU_WIDTH_PX / HU_WIDTH_IN;

export const HU_HOME_MARGIN_LEFT_PX = 24;
export const HU_HOME_MARGIN_RIGHT_PX = 24;
export const HU_HOME_MARGIN_Y_PX = 32;
export const HU_HOME_ZONE_GAP_PX = 24;

export const HU_HOME_COL_CONTROLS_W_PX = 624;
export const HU_HOME_COL_CENTER_W_PX = 672;
export const HU_HOME_COL_RIGHT_W_PX = 408;
export const HU_HOME_PICKER_H_PX = 88;
export const HU_HOME_PICKER_ROW_H_PX = 64;
export const HU_HOME_TILE_H_PX = 144;
export const HU_HOME_BAR_H_PX = 144;
export const HU_HOME_CONNECTIVITY_H_PX = 84.8;
export const HU_HOME_PROJECTION_H_PX = 120;
export const HU_HOME_STATUS_CARD_H_PX = 216;
export const HU_HOME_WEATHER_ICON_SIZE_PX = 48;
export const HU_STATUS_WEATHER_ICON_SIZE_PX = 32;
export const HU_HOME_CAR_DECOR_H_PX = 280;
export const HU_HOME_MEDIA_H_PX = 168;
export const HU_HOME_MAP_MINI_H_PX = 376;
export const HU_HOME_VEHICLE_CARD_H_PX = 504;

export const HU_STEERING_IMAGE_WIDTH_PX = 360;
