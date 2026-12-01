import { useEffect, useState } from "react";
import { formatViClock } from "@/utils/clock-format";

export function TopBarClock() {
  const [tick, setTick] = useState(() => new Date());

  useEffect(() => {
    const id = setInterval(() => setTick(new Date()), 10_000);
    return () => clearInterval(id);
  }, []);

  const { time, date } = formatViClock(tick);
  const [hh, mm] = time.split(":");

  return (
    <div className="flex flex-col" style={{ gap: 2 }} data-area="clock">
      <span className="text-chrome-time tabular-nums text-fog-100">
        {hh}
        <span className="text-fog-500" style={{ margin: "0 4px" }}>:</span>
        {mm}
      </span>
      <span className="text-micro text-fog-300">{date}</span>
    </div>
  );
}
