import { useState } from "react";
import { HU_HOME_CAR_DECOR_H_PX, HU_HOME_COL_CENTER_W_PX } from "@/constants/hu-display";
import coolrayGray from "@/assets/images/coolray_gray.png";
import coolrayBlue from "@/assets/images/coolray_blue.png";
import coolrayRed from "@/assets/images/coolray_red.png";
import coolraySilver from "@/assets/images/coolray_silver.png";
import coolrayWhite from "@/assets/images/coolray_white.png";

const PAINT_OPTIONS = [
  { name: "Trắng", image: coolrayWhite },
  { name: "Đỏ", image: coolrayRed },
  { name: "Xám", image: coolrayGray },
  { name: "Xanh dương", image: coolrayBlue },
  { name: "Bạc", image: coolraySilver },
] as const;

export function CarDecorCard({ dataArea }: { dataArea?: string }) {
  const [paintIndex, setPaintIndex] = useState(0);
  const active = PAINT_OPTIONS[paintIndex];

  return (
    <section
      className="flex shrink-0 flex-col rounded-hu-panel bg-glass-surface shadow-glass backdrop-blur-xl"
      style={{ height: HU_HOME_CAR_DECOR_H_PX, marginTop: "auto", padding: 24 }}
      data-area={dataArea}
    >
      <button
        type="button"
        aria-label={`Đổi màu xe, hiện tại ${active.name}`}
        onClick={() => setPaintIndex((index) => (index + 1) % PAINT_OPTIONS.length)}
        className="flex shrink-0 self-center items-center justify-center rounded-hu-panel focus-visible:outline-2 focus-visible:outline-glass-ink"
        style={{ width: HU_HOME_COL_CENTER_W_PX, marginTop: -64 }}
      >
        <img
          src={active.image}
          alt=""
          aria-hidden
          draggable={false}
          className="select-none"
          style={{ width: HU_HOME_COL_CENTER_W_PX, height: "auto", maxWidth: "none" }}
        />
      </button>
    </section>
  );
}
