export type WeatherLook = { label: string; slug: string };

const WMO_WEATHER: Record<number, WeatherLook> = {
  0: { label: "Trời quang", slug: "day" },
  1: { label: "Ít mây", slug: "cloudy-day-1" },
  2: { label: "Mây rải rác", slug: "cloudy-day-2" },
  3: { label: "Mây phủ kín", slug: "cloudy" },
  45: { label: "Sương mù", slug: "cloudy" },
  48: { label: "Sương mù kết băng", slug: "cloudy" },
  51: { label: "Mưa phùn nhẹ", slug: "rainy-4" },
  53: { label: "Mưa phùn vừa", slug: "rainy-4" },
  55: { label: "Mưa phùn dày", slug: "rainy-5" },
  56: { label: "Phùn băng nhẹ", slug: "rainy-4" },
  57: { label: "Phùn băng dày", slug: "rainy-5" },
  61: { label: "Mưa nhẹ", slug: "rainy-4" },
  63: { label: "Mưa vừa", slug: "rainy-5" },
  65: { label: "Mưa to", slug: "rainy-6" },
  66: { label: "Mưa đóng băng nhẹ", slug: "rainy-5" },
  67: { label: "Mưa đóng băng mạnh", slug: "rainy-6" },
  71: { label: "Tuyết rơi nhẹ", slug: "snowy-4" },
  73: { label: "Tuyết rơi vừa", slug: "snowy-5" },
  75: { label: "Tuyết rơi mạnh", slug: "snowy-6" },
  77: { label: "Tuyết hạt", slug: "snowy-4" },
  80: { label: "Mưa rào nhẹ", slug: "rainy-2" },
  81: { label: "Mưa rào vừa", slug: "rainy-3" },
  82: { label: "Mưa rào dữ dội", slug: "rainy-6" },
  85: { label: "Tuyết rào nhẹ", slug: "snowy-2" },
  86: { label: "Tuyết rào mạnh", slug: "snowy-3" },
  95: { label: "Dông", slug: "thunder" },
  96: { label: "Dông, mưa đá nhẹ", slug: "thunder" },
  97: { label: "Dông mạnh", slug: "thunder" },
  99: { label: "Dông, mưa đá mạnh", slug: "thunder" },
};

const NIGHT_LOOKS: Partial<Record<number, string>> = {
  0: "night",
  1: "cloudy-night-1",
  2: "cloudy-night-2",
  80: "rainy-4",
  81: "rainy-5",
  82: "rainy-6",
  85: "snowy-4",
  86: "snowy-6",
};

export function describeWeather(code: number, isDay: boolean): WeatherLook {
  const fallback = { label: "Thời tiết", slug: "cloudy" };
  const look = WMO_WEATHER[code] ?? fallback;
  const slug = (!isDay && NIGHT_LOOKS[code]) || look.slug;
  return { label: look.label, slug };
}

const DRIZZLE_MIN_MM = 0.1;
const RAIN_MIN_MM = 1;
const CODE_DRIZZLE = 51;
const CODE_RAIN = 61;

export function refineWeatherCode(code: number, precipitationMm: number): number {
  if (code > 3 || precipitationMm < DRIZZLE_MIN_MM) return code;
  return precipitationMm >= RAIN_MIN_MM ? CODE_RAIN : CODE_DRIZZLE;
}
