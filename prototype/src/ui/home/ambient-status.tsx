import { Icon } from "@iconify/react";
import dayjs from "dayjs";
import { useEffect, useState } from "react";
import { HU_HOME_STATUS_CARD_H_PX, HU_HOME_WEATHER_ICON_SIZE_PX } from "@/constants/hu-display";
import { useWeather } from "@/hooks/use-weather";
import { formatViClock } from "@/utils/clock-format";
import { describeWeather } from "@/utils/weather";
import { WeatherIcon } from "@/ui/weather-icon";

function formatMinute(minute: number) {
  return dayjs().startOf("day").add(minute, "minute").format("LT");
}

export function AmbientStatus() {
  const [now, setNow] = useState(() => new Date());
  const { weather } = useWeather();

  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 10_000);
    return () => clearInterval(timer);
  }, []);

  const { time, date } = formatViClock(now);
  const [hours, minutes] = time.split(":");
  const [weekday, dayOfMonth] = date.split("│");
  const minuteOfDay = dayjs(now).diff(dayjs(now).startOf("day"), "minute");
  const sunEvent = weather
    ? minuteOfDay >= weather.sunriseMinute && minuteOfDay < weather.sunsetMinute
      ? { icon: "solar:sunset-linear", label: "Mặt trời lặn", time: formatMinute(weather.sunsetMinute) }
      : { icon: "solar:sunrise-linear", label: "Mặt trời mọc", time: formatMinute(weather.sunriseMinute) }
    : {
        icon: minuteOfDay < 12 * 60 ? "solar:sunrise-linear" : "solar:sunset-linear",
        label: "Mặt trời",
        time: "—",
      };
  const condition = weather
    ? describeWeather(weather.code, weather.isDay)
    : { label: "—", slug: "cloudy" };

  return (
    <section
      className="flex shrink-0 items-center justify-between text-glass-ink"
      style={{ height: HU_HOME_STATUS_CARD_H_PX, padding: 24, gap: 48 }}
      data-area="home-zone-b1"
      aria-label="Ngày, giờ và thời tiết"
    >
      <div className="flex min-w-0 flex-col" style={{ gap: 12 }}>
        <time
          dateTime={now.toISOString()}
          className="whitespace-nowrap text-display font-medium tabular-nums leading-none"
        >
          {hours}
          <span className="text-glass-faint">:</span>
          {minutes}
        </time>
        <span className="whitespace-nowrap text-caption text-glass-muted">
          <span className="text-glass-ink">{weekday}</span> · {dayOfMonth}
        </span>
      </div>
      <div className="flex shrink-0 flex-col items-end" style={{ gap: 8 }}>
        <span className="whitespace-nowrap text-caption leading-none tabular-nums text-glass-ink">
          {weather ? `${weather.tempC}°C` : "—"}
        </span>
        <span className="flex items-center whitespace-nowrap" style={{ gap: 8 }}>
          <WeatherIcon slug={condition.slug} size={HU_HOME_WEATHER_ICON_SIZE_PX} className="opacity-90" />
          <span className="whitespace-nowrap text-micro text-glass-muted">{condition.label}</span>
        </span>
        <span className="flex items-center whitespace-nowrap" style={{ gap: 8 }}>
          <Icon icon={sunEvent.icon} width={32} height={32} className="text-glass-muted" aria-hidden />
          <span className="whitespace-nowrap text-micro text-glass-muted">{sunEvent.label}</span>
          <span className="text-micro text-glass-faint">·</span>
          <span className="whitespace-nowrap text-micro tabular-nums text-glass-muted">{sunEvent.time}</span>
        </span>
      </div>
    </section>
  );
}
