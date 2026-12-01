import { Icon } from "@iconify/react";
import type { ReactNode } from "react";
import { HU_STATUS_WEATHER_ICON_SIZE_PX } from "@/constants/hu-display";
import { describeWeather } from "@/utils/weather";
import { useWeather } from "@/hooks/use-weather";
import { WeatherIcon } from "@/ui/weather-icon";

const SAMPLE = {
  wifi: "Coolray-5G",
  bluetooth: "Galaxy_3395",
};

function StatusBarBlock({ icon, value }: { icon: ReactNode; value: string }) {
  return (
    <div className="flex items-center gap-3">
      {icon}
      <span className="text-micro text-glass-ink">{value}</span>
    </div>
  );
}

export function StatusBar() {
  const { weather } = useWeather();
  const condition = weather
    ? describeWeather(weather.code, weather.isDay)
    : { label: "—", slug: "cloudy" };

  return (
    <header
      className="flex h-14 shrink-0 items-center justify-end gap-8 pr-14"
      data-area="status-bar"
    >
      <StatusBarBlock
        icon={<WeatherIcon slug={condition.slug} size={HU_STATUS_WEATHER_ICON_SIZE_PX} />}
        value={weather ? `${condition.label} ${weather.tempC}°C` : "—"}
      />
      <StatusBarBlock
        icon={<Icon icon="solar:wi-fi-linear" width={28} height={28} aria-hidden className="text-glass-ink" />}
        value={SAMPLE.wifi}
      />
      <StatusBarBlock
        icon={<Icon icon="solar:bluetooth-linear" width={28} height={28} aria-hidden className="text-glass-ink" />}
        value={SAMPLE.bluetooth}
      />
    </header>
  );
}
