import { describe, expect, test } from "bun:test";
import { describeWeather } from "./weather";

const expected: [number, string, string, string?][] = [
  [0, "Trời quang", "day", "night"],
  [1, "Ít mây", "cloudy-day-1", "cloudy-night-1"],
  [2, "Mây rải rác", "cloudy-day-2", "cloudy-night-2"],
  [3, "Mây phủ kín", "cloudy"],
  [45, "Sương mù", "cloudy"],
  [48, "Sương mù kết băng", "cloudy"],
  [51, "Mưa phùn nhẹ", "rainy-4"],
  [53, "Mưa phùn vừa", "rainy-4"],
  [55, "Mưa phùn dày", "rainy-5"],
  [56, "Phùn băng nhẹ", "rainy-4"],
  [57, "Phùn băng dày", "rainy-5"],
  [61, "Mưa nhẹ", "rainy-4"],
  [63, "Mưa vừa", "rainy-5"],
  [65, "Mưa to", "rainy-6"],
  [66, "Mưa đóng băng nhẹ", "rainy-5"],
  [67, "Mưa đóng băng mạnh", "rainy-6"],
  [71, "Tuyết rơi nhẹ", "snowy-4"],
  [73, "Tuyết rơi vừa", "snowy-5"],
  [75, "Tuyết rơi mạnh", "snowy-6"],
  [77, "Tuyết hạt", "snowy-4"],
  [80, "Mưa rào nhẹ", "rainy-2", "rainy-4"],
  [81, "Mưa rào vừa", "rainy-3", "rainy-5"],
  [82, "Mưa rào dữ dội", "rainy-6"],
  [85, "Tuyết rào nhẹ", "snowy-2", "snowy-4"],
  [86, "Tuyết rào mạnh", "snowy-3", "snowy-6"],
  [95, "Dông", "thunder"],
  [96, "Dông, mưa đá nhẹ", "thunder"],
  [97, "Dông mạnh", "thunder"],
  [99, "Dông, mưa đá mạnh", "thunder"],
];

describe("WMO Vietnamese conditions", () => {
  for (const [code, label, day, night = day] of expected) {
    test(`WMO ${code} matches its label and visual day and night`, () => {
      expect(describeWeather(code, true)).toEqual({ label, slug: day });
      expect(describeWeather(code, false)).toEqual({ label, slug: night });
    });
  }
  test("unknown codes use the same fallback day and night", () => {
    for (const code of [-1, 42, 100, Number.NaN]) {
      expect(describeWeather(code, true)).toEqual({ label: "Thời tiết", slug: "cloudy" });
      expect(describeWeather(code, false)).toEqual({ label: "Thời tiết", slug: "cloudy" });
    }
  });
});
