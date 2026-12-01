import { GRID_PADDING_X_PX } from "@/components/hu-grid-overlay";
import { HU_TOP_BAR_HEIGHT_PX } from "@/constants/hu-display";
import { TopBarBluetooth } from "@/ui/top-bar-bluetooth";
import { TopBarClock } from "@/ui/top-bar-clock";
import { TopBarWeather } from "@/ui/top-bar-weather";
import { TopBarWifi } from "@/ui/top-bar-wifi";

export function TopBar() {
  return (
    <header
      className="flex items-center justify-between"
      style={{
        height: HU_TOP_BAR_HEIGHT_PX,
        paddingLeft: GRID_PADDING_X_PX,
        paddingRight: GRID_PADDING_X_PX,
        gap: 48,
      }}
      data-area="top-bar"
    >
      <TopBarClock />
      <div className="flex items-center self-stretch" style={{ gap: 48 }}>
        <TopBarWeather />
        <TopBarWifi />
        <TopBarBluetooth />
      </div>
    </header>
  );
}
