import { Icon } from "@iconify/react";
import { Link, useLocation } from "@tanstack/react-router";
import { clsx } from "clsx";
import { useEffect, useState } from "react";
import { formatViClock } from "@/utils/clock-format";
import { HU_RAIL_TILE_SIZE_PX } from "../constants/hu-display";

export const HU_SIDE_RAIL_WIDTH_PX = 120;

const RAIL_ITEMS = [
  { to: "/coon/home", icon: "solar:home-2-linear", fill: "solar:home-2-bold", label: "Trang chủ" },
  { to: "/coon/apps", icon: "solar:widget-linear", fill: "solar:widget-bold", label: "Ứng dụng" },
  { to: "/coon/hub", icon: "solar:shop-2-linear", fill: "solar:shop-2-bold", label: "Cửa hàng" },
  { to: "/coon/settings", icon: "solar:settings-linear", fill: "solar:settings-bold", label: "Cài đặt" },
  { to: "/coon/vehicle-info", icon: "solar:info-square-linear", fill: "solar:info-square-bold", label: "Xe" },
] as const;

const RAIL_CLOCK_DIGIT_WIDTH_PX = 34;

function RailClock() {
  const [now, setNow] = useState(() => new Date());

  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 10_000);
    return () => clearInterval(timer);
  }, []);

  const { time } = formatViClock(now);
  const [hours, minutes] = time.split(":");

  const digits = (value: string, className: string) => (
    <span className={clsx("flex", className)}>
      {value.split("").map((d, i) => (
        <span key={i} className="flex justify-center" style={{ width: RAIL_CLOCK_DIGIT_WIDTH_PX }}>
          {d}
        </span>
      ))}
    </span>
  );

  return (
    <time dateTime={time} aria-label={time} className="absolute top-8 flex w-full flex-col items-center gap-2 text-rail-clock" data-area="rail-clock">
      {digits(hours, "text-glass-ink")}
      {digits(minutes, "text-glass-muted")}
    </time>
  );
}

export function SideRail() {
  const isHome = useLocation({ select: (location) => location.pathname.replace(/\/$/, "") === "/coon/home" });

  return (
    <nav
      className="relative flex shrink-0 flex-col items-center justify-center"
      style={{ width: HU_SIDE_RAIL_WIDTH_PX, gap: 8 }}
      data-area="side-rail"
    >
      {!isHome && <RailClock />}
      {RAIL_ITEMS.map((item) => (
        <Link
          key={item.to}
          to={item.to}
          aria-label={item.label}
          className="group flex items-center justify-center"
          style={{ height: 88, width: HU_SIDE_RAIL_WIDTH_PX }}
        >
          {({ isActive }) => (
            <span
              className={clsx(
                "flex items-center justify-center rounded-hu-tile transition-colors duration-150",
                isActive ? "bg-glass-surface" : "group-hover:bg-glass-hover",
              )}
              style={{ height: HU_RAIL_TILE_SIZE_PX, width: HU_RAIL_TILE_SIZE_PX }}
            >
              <Icon
                icon={isActive ? item.fill : item.icon}
                width={40}
                height={40}
                className={
                  isActive ? "text-glass-ink" : "text-glass-muted group-hover:text-glass-ink"
                }
              />
            </span>
          )}
        </Link>
      ))}
    </nav>
  );
}
