import cloudy from "@/assets/weather-icons/cloudy.svg";
import cloudyDay1 from "@/assets/weather-icons/cloudy-day-1.svg";
import cloudyDay2 from "@/assets/weather-icons/cloudy-day-2.svg";
import cloudyNight1 from "@/assets/weather-icons/cloudy-night-1.svg";
import cloudyNight2 from "@/assets/weather-icons/cloudy-night-2.svg";
import day from "@/assets/weather-icons/day.svg";
import night from "@/assets/weather-icons/night.svg";
import rainy2 from "@/assets/weather-icons/rainy-2.svg";
import rainy3 from "@/assets/weather-icons/rainy-3.svg";
import rainy4 from "@/assets/weather-icons/rainy-4.svg";
import rainy5 from "@/assets/weather-icons/rainy-5.svg";
import rainy6 from "@/assets/weather-icons/rainy-6.svg";
import snowy2 from "@/assets/weather-icons/snowy-2.svg";
import snowy3 from "@/assets/weather-icons/snowy-3.svg";
import snowy4 from "@/assets/weather-icons/snowy-4.svg";
import snowy5 from "@/assets/weather-icons/snowy-5.svg";
import snowy6 from "@/assets/weather-icons/snowy-6.svg";
import thunder from "@/assets/weather-icons/thunder.svg";

type WeatherIconProps = {
  slug: string;
  size?: number;
  className?: string;
};

// Weather icons: amCharts free animated SVG weather icons (https://www.amcharts.com/free-animated-svg-weather-icons/), CC BY 4.0.
const ICON_URL: Record<string, string> = {
  day,
  night,
  cloudy,
  "cloudy-day-1": cloudyDay1,
  "cloudy-day-2": cloudyDay2,
  "cloudy-night-1": cloudyNight1,
  "cloudy-night-2": cloudyNight2,
  "rainy-2": rainy2,
  "rainy-3": rainy3,
  "rainy-4": rainy4,
  "rainy-5": rainy5,
  "rainy-6": rainy6,
  "snowy-2": snowy2,
  "snowy-3": snowy3,
  "snowy-4": snowy4,
  "snowy-5": snowy5,
  "snowy-6": snowy6,
  thunder,
};

export function WeatherIcon({ slug, size = 24, className }: WeatherIconProps) {
  return (
    <img
      src={ICON_URL[slug] ?? cloudy}
      width={size}
      height={size}
      className={className}
      alt=""
      aria-hidden
    />
  );
}
