import { useState, type ReactNode } from "react";
import {
  HU_HOME_COL_CENTER_W_PX,
  HU_HOME_COL_CONTROLS_W_PX,
  HU_HOME_COL_RIGHT_W_PX,
  HU_HOME_MAP_MINI_H_PX,
  HU_HOME_MARGIN_LEFT_PX,
  HU_HOME_MARGIN_RIGHT_PX,
  HU_HOME_MARGIN_Y_PX,
  HU_HOME_TILE_H_PX,
  HU_HOME_ZONE_GAP_PX,
} from "@/constants/hu-display";
import androidAutoIcon from "@/assets/icons/android-auto.svg";
import autoHoldIcon from "@/assets/icons/auto-hold.svg";
import carplayIcon from "@/assets/icons/carplay.svg";
import hdcIcon from "@/assets/icons/hill-descent-control.svg";
import interiorLightIcon from "@/assets/icons/interior-light.svg";
import wirelessChargeIcon from "@/assets/icons/wireless-charge.svg";
import escIcon from "@/assets/icons/stability-control.svg";
import { AmbientStatus } from "@/ui/home/ambient-status";
import { CarDecorCard } from "@/ui/home/car-decor-card";
import { ClimateCard } from "@/ui/home/climate-card";
import { ConnectivityCard } from "@/ui/home/connectivity-card";
import { MediaCard } from "@/ui/home/media-card";
import { ProjectionTile } from "@/ui/home/projection-tile";
import { SegmentedPicker } from "@/ui/home/segmented-picker";
import { ThemeToggleTile } from "@/ui/home/theme-toggle-tile";
import { ToggleTile } from "@/ui/home/toggle-tile";
import { VehicleStatusCard } from "@/ui/home/vehicle-status-card";
import { ZonePlaceholder } from "@/ui/home/zone-placeholder";
import { createFileRoute } from "@tanstack/react-router";

const DRIVE_MODES = [
  { value: "adaptive", label: "Thích ứng", icon: "mingcute:sparkles-line" },
  { value: "eco", label: "Tiết kiệm", icon: "mingcute:leaf-line" },
  { value: "comfort", label: "Thoả mái", icon: "mingcute:sofa-line" },
  { value: "sport", label: "Thể thao", icon: "mingcute:rocket-line" },
] as const;

type DriveMode = (typeof DRIVE_MODES)[number]["value"];

const DRIVE_MODE_ACCENTS: Record<DriveMode, string> = {
  adaptive: "text-mode-adaptive-ink",
  eco: "text-mode-eco-ink",
  comfort: "text-mode-comfort-ink",
  sport: "text-mode-sport-ink",
};

const STEERING_MODES = [
  { value: "adaptive", label: "Thích ứng" },
  { value: "comfort", label: "Thoả mái" },
  { value: "standard", label: "Tiêu chuẩn" },
  { value: "sport", label: "Thể thao" },
] as const;

type SteeringMode = (typeof STEERING_MODES)[number]["value"];

const WIFI_SAMPLE = { ssid: "Coolray-5G", ip: "10.98.197.218" };
const BT_SAMPLE = { device: "Galaxy_3395" };

export const Route = createFileRoute("/coon/_shell/home")({
  component: HomeScreen,
});

function HomeScreen() {
  const [driveMode, setDriveMode] = useState<DriveMode>("adaptive");
  const [steeringMode, setSteeringMode] = useState<SteeringMode>("standard");

  return (
    <div
      className="flex min-h-0 flex-1"
      style={{
        padding: `${HU_HOME_MARGIN_Y_PX}px ${HU_HOME_MARGIN_RIGHT_PX}px ${HU_HOME_MARGIN_Y_PX}px ${HU_HOME_MARGIN_LEFT_PX}px`,
        gap: HU_HOME_ZONE_GAP_PX,
      }}
    >
      <div
        className="flex min-h-0 flex-col"
        style={{ width: HU_HOME_COL_CONTROLS_W_PX, gap: HU_HOME_ZONE_GAP_PX }}
      >
        <div
          className="flex shrink-0 flex-col rounded-hu-tile bg-glass-surface shadow-glass backdrop-blur-xl"
          style={{ gap: 16, padding: 24 }}
        >
          <SegmentedPicker
            label="Chế độ lái"
            // icon="mingcute:car-line"
            options={DRIVE_MODES}
            value={driveMode}
            onChange={setDriveMode}
            toneByValue={DRIVE_MODE_ACCENTS}
            dataArea="home-zone-a1"
          />
          <SegmentedPicker
            label="Chế độ vô lăng"
            // icon="mingcute:steering-wheel-line"
            options={STEERING_MODES}
            value={steeringMode}
            onChange={setSteeringMode}
            dataArea="home-zone-a2"
          />
        </div>
        <TileGrid
          code="a3"
          size="192×144"
          rows={[
            [
              <ToggleTile
                key="hdc"
                label="Hỗ trợ đổ đèo"
                icon={hdcIcon}
                dataArea="home-zone-a3-hdc"
              />,
              <ToggleTile
                key="autohold"
                label="Giữ phanh tự động"
                icon={autoHoldIcon}
                dataArea="home-zone-a3-autohold"
              />,
              <ToggleTile
                key="esc"
                label="Tắt cân bằng điện tử"
                icon={escIcon}
                tone="warning"
                dataArea="home-zone-a3-esc"
              />,
            ],
            [
              <ToggleTile
                key="interior-light"
                label="Đèn nội thất"
                icon={interiorLightIcon}
                dataArea="home-zone-a3-interior-light"
              />,
              <ToggleTile
                key="wireless-charge"
                label="Sạc không dây"
                icon={wirelessChargeIcon}
                dataArea="home-zone-a3-wireless-charge"
              />,

              <ThemeToggleTile key="theme" dataArea="home-zone-a3-theme" />,
            ],
          ]}
        />
        <ClimateCard dataArea="home-zone-a4" />
        <div
          className="flex shrink-0"
          style={{ gap: HU_HOME_ZONE_GAP_PX }}
          data-area="home-zone-a5"
        >
          <div className="min-w-0 flex-1">
            <ConnectivityCard
              label="WiFi"
              iconName="solar:wi-fi-linear"
              offIconName="solar:wi-fi-off-linear"
              kinds={["connected", "disconnected", "off"]}
              connectedName={WIFI_SAMPLE.ssid}
              connectedSub={WIFI_SAMPLE.ip}
              dataArea="home-zone-a5-wifi"
            />
          </div>
          <div className="min-w-0 flex-1">
            <ConnectivityCard
              label="Bluetooth"
              iconName="solar:bluetooth-linear"
              offIconName="solar:bluetooth-linear"
              kinds={["connected", "disconnected"]}
              defaultKind="disconnected"
              connectedName={BT_SAMPLE.device}
              dataArea="home-zone-a5-bluetooth"
            />
          </div>
        </div>
      </div>

      <div
        className="flex min-h-0 flex-col"
        style={{ width: HU_HOME_COL_CENTER_W_PX, gap: HU_HOME_ZONE_GAP_PX }}
      >
        <AmbientStatus />
        <CarDecorCard dataArea="home-zone-b3" />
        <div className="flex shrink-0" style={{ gap: HU_HOME_ZONE_GAP_PX }} data-area="home-zone-b3-projection">
          <ProjectionTile label="Android Auto" icon={androidAutoIcon} dataArea="home-zone-b3-android-auto" />
          <ProjectionTile label="Apple CarPlay" icon={carplayIcon} dataArea="home-zone-b3-carplay" />
        </div>
        <MediaCard dataArea="home-zone-b4" />
      </div>

      <div
        className="flex min-h-0 flex-col"
        style={{ width: HU_HOME_COL_RIGHT_W_PX, gap: HU_HOME_ZONE_GAP_PX }}
      >
        <ZonePlaceholder
          code="C1"
          name="Map mini — vị trí · tap mở map"
          size="408×376"
          height={HU_HOME_MAP_MINI_H_PX}
        />
        <VehicleStatusCard dataArea="home-zone-c2" />
      </div>
    </div>
  );
}

type TileGridProps = {
  code: string;
  size: string;
  height?: number;
  rows: (string | ReactNode | null)[][];
};

function TileGrid({ code, size, height = HU_HOME_TILE_H_PX, rows }: TileGridProps) {
  return (
    <div
      className="flex shrink-0 flex-col"
      style={{ gap: HU_HOME_ZONE_GAP_PX }}
      data-area={`home-zone-${code}`}
    >
      {rows.map((row, rowIndex) => {
        const tileWidth = `calc((100% - ${(row.length - 1) * HU_HOME_ZONE_GAP_PX}px) / ${row.length})`;
        return (
          <div key={rowIndex} className="flex" style={{ height, gap: HU_HOME_ZONE_GAP_PX }}>
            {row.map((tile, tileIndex) => {
              const key = typeof tile === "string" ? tile : tileIndex;
              return (
                <div key={key} className="shrink-0" style={{ width: tileWidth }}>
                  {typeof tile === "string" ? (
                    <div
                      className="flex h-full items-start rounded-hu-tile bg-glass-surface backdrop-blur-xl"
                      style={{ padding: 16 }}
                    >
                      <span className="text-micro text-glass-muted">{tile}</span>
                      <span className="ml-auto shrink-0 pl-2 font-mono text-micro text-glass-faint">
                        {size}
                      </span>
                    </div>
                  ) : (
                    tile
                  )}
                </div>
              );
            })}
          </div>
        );
      })}
    </div>
  );
}
