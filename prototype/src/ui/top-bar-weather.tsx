import { describeWeather } from "@/utils/weather";
import { useWeather } from "@/hooks/use-weather";
import { TopBarBlock } from "@/ui/top-bar-block";
import { WeatherIcon } from "@/ui/weather-icon";

export function TopBarWeather() {
  const { weather, refresh } = useWeather();
  const condition = weather
    ? describeWeather(weather.code, weather.isDay)
    : { label: "—", slug: "cloudy" };

  return (
    <TopBarBlock
      iconNode={<WeatherIcon slug={condition.slug} size={40} />}
      value={weather ? `${weather.tempC}°C` : "—"}
      sub={condition.label}
      onClick={refresh}
    />
  );
}
