import wheelImage from "../../../assets/images/coolray-wheel.png";
import { HU_STEERING_IMAGE_WIDTH_PX } from "@/constants/hu-display";
import { Icon } from "@iconify/react";
import { useAtomValue, useSetAtom } from "jotai";
import { hubRequestedPackageAtom, steeringReadyAtom } from "@/hooks/hub-install-state";
import { Link, createFileRoute } from "@tanstack/react-router";
import { clsx } from "clsx";
import { useState } from "react";
import { Modal, ModalButton } from "@/ui/modal";
import { StatusBar } from "@/ui/status-bar";

export const Route = createFileRoute("/coon/_shell/settings")({
  component: SettingsPrototype,
});

const CATEGORIES = [
  {
    id: "system",
    label: "Hệ thống",
    icon: "solar:cpu-linear",
    activeIcon: "solar:cpu-bold",
  },
  {
    id: "display",
    label: "Hiển thị",
    icon: "solar:display-linear",
    activeIcon: "solar:display-bold",
  },
  {
    id: "steering",
    label: "Phím vô lăng",
    icon: "solar:gamepad-linear",
    activeIcon: "solar:gamepad-bold",
  },
  {
    id: "developer",
    label: "Chế độ nhà phát triển",
    icon: "solar:code-linear",
    activeIcon: "solar:code-bold",
  },
] as const;

type CategoryId = (typeof CATEGORIES)[number]["id"];

const LANGUAGES = [
  { value: "vi", label: "Tiếng Việt" },
  { value: "en", label: "English" },
  { value: "zh", label: "中文" },
] as const;

type Language = (typeof LANGUAGES)[number]["value"];

function RowDivider() {
  return <div aria-hidden className="h-px bg-glass-tint-border/40" />;
}

function Switch({ on }: { on: boolean }) {
  return (
    <span
      aria-hidden
      className={clsx(
        "relative flex h-9 w-18 shrink-0 items-center rounded-full border transition-colors duration-150 ease-out",
        on ? "border-transparent bg-accent-primary-ink" : "border-transparent bg-glass-muted",
      )}
    >
      <span
        className={clsx(
          "absolute left-1 size-7 rounded-full bg-glass-surface-strong shadow-glass transition-transform duration-200 ease-out",
          on && "translate-x-9",
        )}
      />
    </span>
  );
}

function LanguageModal({
  language,
  onLanguageChange,
  onClose,
}: {
  language: Language;
  onLanguageChange: (value: Language) => void;
  onClose: () => void;
}) {
  return (
    <Modal label="Chọn ngôn ngữ hệ thống" title="Ngôn ngữ hệ thống" onClose={onClose}>
      <div role="radiogroup" aria-label="Ngôn ngữ hệ thống" className="flex flex-col">
        {LANGUAGES.map((option) => {
          const selected = option.value === language;
          return (
            <button
              key={option.value}
              type="button"
              role="radio"
              aria-checked={selected}
              onClick={() => {
                onLanguageChange(option.value);
                onClose();
              }}
              className={clsx(
                "flex h-18 items-center rounded-hu-tile px-3 text-left text-micro transition-colors duration-150 hover:bg-glass-inset -mx-3",
                selected ? "text-glass-ink" : "text-glass-muted hover:text-glass-ink",
              )}
            >
              {option.label}
              {selected && (
                <Icon
                  icon="solar:check-circle-bold"
                  width={28}
                  height={28}
                  aria-hidden
                  className="ml-auto shrink-0 text-accent-primary-ink"
                />
              )}
            </button>
          );
        })}
      </div>
    </Modal>
  );
}

function SystemPanel({
  language,
  autoStart,
  onAutoStartChange,
  onOpenLanguage,
}: {
  language: Language;
  autoStart: boolean;
  onAutoStartChange: (value: boolean) => void;
  onOpenLanguage: () => void;
}) {
  return (
    <div className="flex flex-col">
      <button
        type="button"
        onClick={onOpenLanguage}
        className="group flex h-18 items-center gap-3 rounded-hu-tile px-3 py-3 text-left transition-colors duration-150 hover:bg-glass-inset -mx-3"
      >
        <div className="flex min-w-0 flex-col gap-1">
          <span className="truncate text-micro text-glass-ink">Ngôn ngữ hệ thống</span>
          <span className="truncate text-micro text-glass-muted">
            Ngôn ngữ của hệ điều hành trên xe
          </span>
        </div>
        <span className="ml-auto flex shrink-0 items-center gap-1 text-micro text-glass-muted group-hover:text-glass-ink">
          {LANGUAGES.find((option) => option.value === language)?.label}
          <Icon icon="solar:alt-arrow-right-linear" width={20} height={20} aria-hidden />
        </span>
      </button>
      <button
        type="button"
        aria-pressed={autoStart}
        onClick={() => onAutoStartChange(!autoStart)}
        className="group flex h-18 items-center gap-3 rounded-hu-tile px-3 py-3 text-left transition-colors duration-150 hover:bg-glass-inset -mx-3"
      >
        <div className="flex min-w-0 flex-col gap-1">
          <span className="truncate text-micro text-glass-ink">Khởi động Coon cùng hệ thống</span>
          <span className="truncate text-micro text-glass-muted">
            Tự động mở Coon khi khởi động xe
          </span>
        </div>
        <span className="ml-auto flex shrink-0 items-center">
          <Switch on={autoStart} />
        </span>
      </button>
    </div>
  );
}

const DEVELOPER_OPTIONS = [
  {
    id: "wifiOnStart",
    label: "Bật Wi-Fi khi xe khởi động",
    description: "Tự động bật lại Wi-Fi mỗi khi xe khởi động",
    enabled: true,
  },
  {
    id: "adbWifi",
    label: "Bật ADB qua Wi-Fi",
    description: "Mở cổng ADB 5555 để debug từ máy tính",
    enabled: true,
  },
  {
    id: "adbUsb",
    label: "Bật ADB qua USB",
    description: "Chuyển cổng USB sang device mode; Android Auto / CarPlay sẽ tắt",
    enabled: false,
  },
] as const;

type DeveloperOptionId = (typeof DEVELOPER_OPTIONS)[number]["id"];

function DeveloperPanel({
  settings,
  onToggle,
}: {
  settings: Record<DeveloperOptionId, boolean>;
  onToggle: (id: DeveloperOptionId) => void;
}) {
  return (
    <div className="flex flex-col gap-2">
      {DEVELOPER_OPTIONS.map((option) => (
        <button
          key={option.id}
          type="button"
          role="switch"
          aria-checked={settings[option.id]}
          aria-labelledby={`${option.id}-label`}
          aria-describedby={`${option.id}-description`}
          onClick={() => onToggle(option.id)}
          className="flex min-h-18 items-center gap-6 rounded-hu-tile px-3 py-4 text-left transition-colors duration-150 hover:bg-glass-inset -mx-3"
        >
          <div className="flex min-w-0 flex-1 flex-col gap-1">
            <span id={`${option.id}-label`} className="text-micro text-glass-ink">
              {option.label}
            </span>
            <span id={`${option.id}-description`} className="text-micro text-glass-muted">
              {option.description}
            </span>
          </div>
          <Switch on={settings[option.id]} />
        </button>
      ))}
    </div>
  );
}

function CategoryPlaceholder({ label }: { label: string }) {
  return (
    <div className="flex h-full flex-col items-center justify-center gap-4">
      <Icon
        icon="solar:widget-add-linear"
        width={64}
        height={64}
        aria-hidden
        className="text-glass-faint"
      />
      <h2 className="text-heading text-glass-ink">{label}</h2>
      <p className="text-caption text-glass-muted">Phần này đang được thiết kế.</p>
    </div>
  );
}

function SettingsPrototype() {
  const [category, setCategory] = useState<CategoryId>("system");
  const [language, setLanguage] = useState<Language>("vi");
  const [autoStart, setAutoStart] = useState(true);
  const [developerSettings, setDeveloperSettings] = useState<Record<DeveloperOptionId, boolean>>({
    wifiOnStart: true,
    adbWifi: true,
    adbUsb: false,
  });
  const [languageModalOpen, setLanguageModalOpen] = useState(false);

  const activeCategory = CATEGORIES.find((item) => item.id === category) ?? CATEGORIES[0];

  return (
    <div className="flex h-full min-h-0 flex-col" data-prototype="settings">
      <StatusBar />
      <div className="flex min-h-0 flex-1 gap-8 px-8 pb-8">
        <nav
          aria-label="Danh mục cài đặt"
          className="flex w-80 shrink-0 flex-col gap-1"
          data-area="settings-master"
        >
          {CATEGORIES.map((item) => {
            const active = category === item.id;
            return (
              <button
                key={item.id}
                type="button"
                aria-pressed={active}
                onClick={() => setCategory(item.id)}
                className={clsx(
                  "flex h-18 items-center gap-3 rounded-hu-tile px-3 text-left transition-colors duration-150",
                  active
                    ? "bg-glass-surface text-glass-ink"
                    : "text-glass-muted hover:bg-glass-inset hover:text-glass-ink",
                )}
              >
                <Icon
                  icon={active ? item.activeIcon : item.icon}
                  width={32}
                  height={32}
                  aria-hidden
                  className="shrink-0"
                />
                <span className="truncate text-micro">{item.label}</span>
              </button>
            );
          })}
        </nav>
        <section
          className="flex min-h-0 flex-1 flex-col rounded-hu-panel border border-glass-tint-border/50 bg-glass-surface p-6"
          data-area="settings-detail"
        >
          {category === "system" ? (
            <SystemPanel
              language={language}
              autoStart={autoStart}
              onAutoStartChange={setAutoStart}
              onOpenLanguage={() => setLanguageModalOpen(true)}
            />
          ) : category === "steering" ? (
            <SteeringWheelPanel />
          ) : category === "developer" ? (
            <DeveloperPanel
              settings={developerSettings}
              onToggle={(id) =>
                setDeveloperSettings((current) => ({ ...current, [id]: !current[id] }))
              }
            />
          ) : (
            <CategoryPlaceholder label={activeCategory.label} />
          )}
        </section>
      </div>
      {languageModalOpen && (
        <LanguageModal
          language={language}
          onLanguageChange={setLanguage}
          onClose={() => setLanguageModalOpen(false)}
        />
      )}
    </div>
  );
}

const ACTIONS = [
  "Không làm gì",
  "Đổi nguồn nhạc",
  "Camera 360",
  "Mở Coon",
  "Cài đặt xe",
  "Android Auto",
  "Về màn hình chính",
] as const;
const PRESSES = ["Nhấn một lần", "Nhấn hai lần", "Nhấn giữ"] as const;
const DEFAULTS = [6, 0, 0, 1, 0, 0];

// UI-only mock: no hardware calls or persistence.
function SteeringWheelPanel() {
  const ready = useAtomValue(steeringReadyAtom);
  const requestPackage = useSetAtom(hubRequestedPackageAtom);
  const [mappings, setMappings] = useState(DEFAULTS);
  const [editing, setEditing] = useState<number | null>(null);
  const [resetOpen, setResetOpen] = useState(false);
  return (
    <div
      className="flex min-h-0 flex-1 flex-col gap-4"
      data-steering-state={ready ? "ready" : "unpatched"}
    >
      {!ready && (
        <div
          role="alert"
          className="flex items-center gap-4 rounded-hu-tile border border-warning-tint-border bg-warning-tint px-4 py-3"
        >
          <Icon
            icon="solar:info-circle-linear"
            width={28}
            height={28}
            aria-hidden
            className="shrink-0 text-warning-ink"
          />
          <div className="min-w-0 flex-1">
            <h3 className="text-micro font-normal text-glass-ink">Cần cập nhật AutoKeyServer</h3>
            <p className="mt-1 text-micro leading-relaxed text-glass-muted">
              Cài bản vá từ Hub để mở khóa tùy chỉnh phím vô lăng.
            </p>
          </div>
          <Link
            to="/coon/hub"
            onClick={() => requestPackage("com.flyme.auto.keyserver")}
            className="ml-auto inline-flex h-18 shrink-0 items-center justify-center gap-3 rounded-hu-pill border border-warning-tint-border bg-glass-surface px-6 text-micro text-warning-ink transition-colors duration-150 hover:bg-glass-surface-strong"
          >
            Mở Hub
            <Icon icon="solar:alt-arrow-right-linear" width={24} height={24} aria-hidden />
          </Link>
        </div>
      )}
      <div className="flex shrink-0 items-center gap-12">
        <figure
          className="relative order-2 shrink-0 overflow-hidden rounded-hu-tile"
          style={{ width: HU_STEERING_IMAGE_WIDTH_PX }}
          aria-label="Vị trí phím GELLY và MODE trên vô lăng Coolray"
        >
          <img
            src={wheelImage}
            alt="Vô lăng Coolray"
            draggable={false}
            className="absolute inset-x-0 top-0 block h-auto w-full"
          />
          <svg
            viewBox="0 0 1372 1346"
            className="pointer-events-none relative block h-auto w-full"
            aria-hidden
          >
            <g
              fill="none"
              stroke="var(--color-accent-primary-ink)"
              strokeWidth={10}
              strokeLinecap="round"
            >
              <path d="M1049 401V508" />
              <path d="M1062 665V780" />
            </g>
            <g
              fill="var(--color-accent-primary-ink)"
              stroke="var(--color-glass-surface-strong)"
              strokeWidth={8}
            >
              <circle cx={1049} cy={508} r={20} />
              <circle cx={1062} cy={665} r={20} />
            </g>
            <g
              fill="var(--color-glass-surface-strong)"
              stroke="var(--color-accent-primary-ink)"
              strokeWidth={6}
            >
              <rect x={874} y={318} width={350} height={116} rx={58} />
              <rect x={887} y={780} width={350} height={116} rx={58} />
            </g>
            <g
              fill="var(--color-glass-ink)"
              fontSize={78}
              fontWeight={400}
              textAnchor="middle"
              dominantBaseline="central"
            >
              <text x={1049} y={376}>
                GELLY
              </text>
              <text x={1062} y={838}>
                MODE
              </text>
            </g>
          </svg>
        </figure>
        <div className="flex min-w-0 flex-1 flex-col gap-8">
          {["GELLY", "MODE"].map((key, group) => (
            <section key={key} className="min-w-0" aria-label={key}>
              <h3 className="mb-2 px-3 text-micro text-glass-muted">{key}</h3>
              {PRESSES.map((press, index) => {
                const slot = group * 3 + index;
                return (
                  <button
                    key={press}
                    type="button"
                    disabled={!ready}
                    onClick={() => setEditing(slot)}
                    className="flex h-18 w-full items-center gap-3 rounded-hu-tile px-3 text-left text-micro text-glass-ink enabled:hover:bg-glass-inset disabled:opacity-40"
                    aria-label={`${key} · ${press} · ${ACTIONS[mappings[slot]!]}`}
                  >
                    <span className="shrink-0">{press}</span>
                    <span className="ml-auto truncate text-glass-muted">
                      {ACTIONS[mappings[slot]!]}
                    </span>
                    <Icon
                      icon="solar:alt-arrow-right-linear"
                      className="size-6 shrink-0 text-glass-muted"
                      aria-hidden
                    />
                  </button>
                );
              })}
            </section>
          ))}
        </div>
      </div>
      <button
        type="button"
        disabled={!ready}
        onClick={() => setResetOpen(true)}
        className="mt-auto flex h-18 shrink-0 items-center justify-center gap-3 self-start rounded-hu-pill px-6 text-micro font-normal text-accent-primary-ink disabled:opacity-40"
      >
        <Icon icon="solar:restart-linear" width={24} height={24} aria-hidden />
        Khôi phục mặc định
      </button>
      {editing !== null && (
        <Modal
          label="Chọn hành động phím vô lăng"
          title={`${editing < 3 ? "GELLY" : "MODE"} · ${PRESSES[editing % 3]}`}
          onClose={() => setEditing(null)}
        >
          <div role="radiogroup" aria-label="Hành động">
            {ACTIONS.map((action, index) => (
              <button
                key={action}
                type="button"
                role="radio"
                aria-checked={mappings[editing] === index}
                onClick={() => {
                  setMappings((current) =>
                    current.map((value, slot) => (slot === editing ? index : value)),
                  );
                  setEditing(null);
                }}
                className="flex h-18 w-full items-center rounded-hu-tile px-3 text-left text-micro text-glass-ink hover:bg-glass-inset"
              >
                {action}
                {mappings[editing] === index && (
                  <Icon
                    icon="solar:check-circle-bold"
                    className="ml-auto size-7 text-accent-primary-ink"
                    aria-hidden
                  />
                )}
              </button>
            ))}
          </div>
        </Modal>
      )}
      {resetOpen && (
        <Modal
          label="Khôi phục phím vô lăng"
          title="Khôi phục mặc định?"
          onClose={() => setResetOpen(false)}
          footer={
            <>
              <ModalButton onClick={() => setResetOpen(false)}>Hủy</ModalButton>
              <ModalButton
                variant="accent"
                onClick={() => {
                  setMappings([...DEFAULTS]);
                  setResetOpen(false);
                }}
              >
                Khôi phục
              </ModalButton>
            </>
          }
        >
          <p className="text-micro text-glass-muted">
            Khôi phục cả sáu thao tác: GELLY nhấn một lần về màn hình chính, MODE nhấn một lần đổi
            nguồn nhạc; các thao tác còn lại không làm gì.
          </p>
        </Modal>
      )}
    </div>
  );
}
