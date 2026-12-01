const TYPE_SCALE = [
  { token: "display", sample: "0h32p còn lại", className: "text-display" },
  { token: "title", sample: "Bài hát đang phát", className: "text-title" },
  { token: "heading", sample: "Định vị xe", className: "text-heading" },
  { token: "body+", sample: "Nhiên liệu còn 42%", className: "text-body-plus" },
  { token: "body", sample: "Cửa xe đang mở ở phía hành khách", className: "text-body" },
  { token: "caption", sample: "Cập nhật lúc 18:42 · Khoảng cách 320 m", className: "text-caption" },
  { token: "micro", sample: "km/h · °C · bar · 0–100%", className: "text-micro" },
] as const;

const CLOCK_DEMO = ["11:11", "08:08"] as const;

const WEIGHTS = [
  { token: "w400", weight: "font-normal" },
  { token: "w500", weight: "font-medium" },
  { token: "w600", weight: "font-semibold" },
] as const;

export function TypographySpecimen() {
  return (
    <div
      className="flex h-full gap-12 bg-paper-bg px-12 pt-10 text-paper-ink"
      style={{ width: 1920 }}
    >
      <div className="flex-1">
        <p className="font-mono text-tool-md uppercase text-paper-muted">Type scale · 1dp = 1px</p>
        <div className="mt-6 flex flex-col gap-7">
          {TYPE_SCALE.map((row) => (
            <div key={row.token} className="flex items-baseline gap-6">
              <span className="w-28 shrink-0 text-right font-mono text-tool-md text-paper-muted">
                {row.token}
              </span>
              <span className={row.className}>{row.sample}</span>
            </div>
          ))}
        </div>
        <div className="mt-10 flex flex-col gap-3 border-t border-paper-border pt-8">
          {WEIGHTS.map((row) => (
            <div key={row.token} className="flex items-baseline gap-6">
              <span className="w-28 shrink-0 text-right font-mono text-tool-md text-paper-muted">
                {row.token}
              </span>
              <span className={`text-body-plus ${row.weight}`}>
                Sedan trắng biển 30K-123.45
              </span>
            </div>
          ))}
        </div>
      </div>
      <div className="flex w-2xl shrink-0 flex-col gap-10">
        <div>
          <p className="font-mono text-tool-md uppercase text-paper-muted">
            Số glance-critical · font-num = Roboto Mono
          </p>
          <div className="mt-4 flex gap-6">
            {CLOCK_DEMO.map((clock) => (
              <div
                key={clock}
                className="flex h-32 w-70 items-center justify-center rounded-lg border border-paper-border bg-white"
              >
                <span className="font-num text-display leading-none">{clock}</span>
              </div>
            ))}
          </div>
          <p className="mt-3 text-caption text-paper-muted">
            Lexend digits proportional (0.50–0.62em) — mọi chỗ có số bắt buộc dùng `font-num`
          </p>
        </div>
        <div>
          <p className="font-mono text-tool-md uppercase text-paper-muted">
            Dấu xếp tầng · line-height 1.5
          </p>
          <p className="mt-4 text-body">
            Kiểm tra áp suất lốp: bánh trước trái 2.4 bar, bánh sau phải 2.2 bar. Quy trình hòa khí
            đã hoàn tất, đề nghị bảo dưỡng định kỳ. Hệ thống sửa lỗi đọc chính xác: hở, ở, ỡ, ợ, ệ,
            ắ.
          </p>
        </div>
        <p className="mt-auto font-mono text-tool-md text-paper-muted">
          @fontsource-variable/lexend · wght 100–900 · số = Roboto Mono qua font-num
        </p>
      </div>
    </div>
  );
}
