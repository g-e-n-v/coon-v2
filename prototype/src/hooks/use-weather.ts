import { useEffect, useState } from "react";
import { refineWeatherCode } from "@/utils/weather";

const FALLBACK_LOCATION = { latitude: 16.0678, longitude: 108.2208 };
const REFRESH_MS = 10 * 60 * 1000;
const GEO_TIMEOUT_MS = 10_000;
const GEO_MAX_AGE_MS = 5 * 60_000;

export type WeatherSnapshot = {
  tempC: number;
  code: number;
  isDay: boolean;
  sunriseMinute: number;
  sunsetMinute: number;
};

function isoToMinuteOfDay(iso: string) {
  const [hour, minute] = iso.split("T")[1].split(":").map(Number);
  return hour * 60 + minute;
}

type Coords = { latitude: number; longitude: number };

function currentCoords(): Promise<Coords> {
  return new Promise((resolve) => {
    if (typeof navigator === "undefined" || !("geolocation" in navigator)) {
      resolve(FALLBACK_LOCATION);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) =>
        resolve({ latitude: position.coords.latitude, longitude: position.coords.longitude }),
      () => resolve(FALLBACK_LOCATION),
      { enableHighAccuracy: false, timeout: GEO_TIMEOUT_MS, maximumAge: GEO_MAX_AGE_MS },
    );
  });
}

let snapshot: WeatherSnapshot | null = null;
let pollTimer: ReturnType<typeof setInterval> | null = null;
const listeners = new Set<React.Dispatch<React.SetStateAction<WeatherSnapshot | null>>>();

async function fetchWeather() {
  try {
    const location = await currentCoords();
    const url =
      `https://api.open-meteo.com/v1/forecast?latitude=${location.latitude}&longitude=${location.longitude}` +
      "&current=temperature_2m,weather_code,is_day,precipitation&daily=sunrise,sunset&timezone=auto&forecast_days=1";
    const response = await fetch(url);
    const json = await response.json();
    if (!response.ok || json.error) throw new Error(String(json.reason ?? response.status));
    const next: WeatherSnapshot = {
      tempC: Math.round(json.current.temperature_2m),
      code: refineWeatherCode(json.current.weather_code, json.current.precipitation ?? 0),
      isDay: json.current.is_day === 1,
      sunriseMinute: isoToMinuteOfDay(json.daily.sunrise[0]),
      sunsetMinute: isoToMinuteOfDay(json.daily.sunset[0]),
    };
    snapshot = next;
    listeners.forEach((listener) => listener(next));
  } catch {
    /* giữ dữ liệu cũ, đợi chu kỳ sau */
  }
}

function ensurePolling() {
  if (pollTimer) return;
  fetchWeather();
  pollTimer = setInterval(fetchWeather, REFRESH_MS);
}

function stopPollingIfIdle() {
  if (listeners.size === 0 && pollTimer) {
    clearInterval(pollTimer);
    pollTimer = null;
  }
}

export function useWeather() {
  const [weather, setWeather] = useState<WeatherSnapshot | null>(snapshot);

  useEffect(() => {
    listeners.add(setWeather);
    ensurePolling();
    return () => {
      listeners.delete(setWeather);
      stopPollingIfIdle();
    };
  }, []);

  return { weather, refresh: fetchWeather };
}
