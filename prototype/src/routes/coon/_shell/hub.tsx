import { Icon } from "@iconify/react";
import { createFileRoute } from "@tanstack/react-router";
import { clsx } from "clsx";
import dayjs from "dayjs";
import { maxBy, uniq } from "lodash-es";
import { matchesHubSearch } from "@/utils/hub-search";
import { Fragment, useEffect, useState } from "react";
import { useAtom } from "jotai";
import {
  hubInstallStatesAtom,
  hubRequestedPackageAtom,
  type InstallState,
} from "@/hooks/hub-install-state";
import { Modal, ModalButton } from "@/ui/modal";
import { StatusBar } from "@/ui/status-bar";

export const Route = createFileRoute("/coon/_shell/hub")({
  component: HubPrototype,
});

const HUB_URL = "https://raw.githubusercontent.com/g-e-n-v/coon-hub/refs/heads/main/hub.json";
const HUB_BASE = new URL(".", HUB_URL).href;

type HubRelease = {
  releaseAt: string;
  versionCode: number;
  apk: string;
  sha256: string;
  size: number;
  notes?: string[];
};

type HubFactory = {
  versionCode: number;
  sha256: string;
  apk: string;
  size: number;
};

type HubApp = {
  package: string;
  name: string;
  summary: string;
  tags: string[];
  icon: string;
  requires?: string[];
  factory?: HubFactory;
  releases: HubRelease[];
};

type HubCatalog = { schemaVersion: number; apps: HubApp[] };

function latestRelease(app: HubApp) {
  return maxBy(app.releases, (release) => release.versionCode);
}

function formatDate(iso: string) {
  return dayjs(iso).format("DD/MM/YYYY");
}

function formatSize(bytes: number) {
  return `${(bytes / (1024 * 1024)).toLocaleString("vi-VN", { maximumFractionDigits: 1 })} MB`;
}

const tagColors: Record<string, string> = {
  "Hệ thống": "bg-mode-adaptive/10 text-mode-adaptive-ink",
  "Bản đồ": "bg-mode-sport/10 text-mode-sport-ink",
  "Âm thanh": "bg-mode-eco/10 text-mode-eco-ink",
  "Giải trí": "bg-mode-comfort/10 text-mode-comfort-ink",
  "Tiện ích": "bg-warning-tint text-warning-ink",
};

const installActions = {
  install: {
    label: "Cài đặt",
    icon: "solar:download-minimalistic-linear",
    colors:
      "bg-glass-tint text-accent-primary-ink hover:bg-glass-tint-border/60 focus-visible:outline-accent-primary-ink",
  },
  uninstall: {
    label: "Gỡ cài đặt",
    icon: "solar:trash-bin-trash-linear",
    colors:
      "bg-mode-sport/10 text-mode-sport-ink hover:bg-mode-sport/20 focus-visible:outline-mode-sport-ink",
  },
  update: {
    label: "Cập nhật",
    icon: "solar:refresh-linear",
    colors:
      "bg-mode-eco/10 text-mode-eco-ink hover:bg-mode-eco/20 focus-visible:outline-mode-eco-ink",
  },
  removeUpdates: {
    label: "Gỡ cập nhật",
    icon: "solar:trash-bin-trash-linear",
    colors:
      "bg-mode-sport/10 text-mode-sport-ink hover:bg-mode-sport/20 focus-visible:outline-mode-sport-ink",
  },
} as const;

type HubAction = keyof typeof installActions;

function cardActions(app: HubApp, state: InstallState): { primary: HubAction; secondary: HubAction | null } {
  if (state === "available") return { primary: "install", secondary: null };
  if (state === "update") return { primary: "update", secondary: app.factory ? "removeUpdates" : null };
  return { primary: app.factory ? "removeUpdates" : "uninstall", secondary: null };
}

function AppIcon({ app }: { app: HubApp }) {
  const [failed, setFailed] = useState(false);

  return (
    <div className="flex size-14 shrink-0 items-center justify-center overflow-hidden rounded-2xl bg-glass-inset/50">
      {failed ? (
        <Icon icon="solar:box-linear" className="size-8 text-glass-muted" aria-hidden />
      ) : (
        <img
          src={`${HUB_BASE}${app.icon}`}
          alt=""
          className="size-14 object-cover"
          onError={() => setFailed(true)}
        />
      )}
    </div>
  );
}

function AppCard({
  app,
  state,
  onAction,
  onSecondary,
}: {
  app: HubApp;
  state: InstallState;
  onAction: () => void;
  onSecondary: () => void;
}) {
  const { primary, secondary } = cardActions(app, state);
  const action = installActions[primary];
  const release = latestRelease(app);
  const version = release?.versionCode ?? app.factory?.versionCode;
  const size = release?.size ?? app.factory?.size;

  return (
    <article className="flex min-w-0 flex-col gap-3 rounded-hu-tile bg-glass-surface p-6">
      <div className="flex min-w-0 items-center gap-4">
        <AppIcon app={app} />
        <div className="min-w-0">
          <h2 className="truncate text-micro" title={app.name}>
            {app.name}
          </h2>
          <p className="truncate font-num text-micro text-glass-muted" title={app.package}>
            {app.package}
          </p>
        </div>
      </div>
      <p className="truncate text-micro leading-normal text-glass-muted" title={app.summary}>
        {app.summary}
      </p>
      <div className="mt-2 flex flex-wrap items-center gap-x-6 gap-y-1 font-num text-micro text-glass-muted">
        {release && (
          <span className="flex items-center gap-2">
            <Icon icon="solar:calendar-linear" className="size-6 shrink-0" aria-hidden />
            {formatDate(release.releaseAt)}
          </span>
        )}
        {version !== undefined && (
          <span className="flex items-center gap-2">
            <Icon icon="solar:history-2-linear" className="size-6 shrink-0" aria-hidden />
            {release ? `v${version}` : `factory v${version}`}
          </span>
        )}
        {size !== undefined && (
          <span className="flex items-center gap-2">
            <Icon icon="solar:sd-card-linear" className="size-6 shrink-0" aria-hidden />
            {formatSize(size)}
          </span>
        )}
      </div>
      <div className="mt-auto flex min-h-14 items-center justify-between gap-6 border-t border-glass-tint-border/40 pt-4">
        <div className="flex min-w-0 flex-wrap content-start gap-2" aria-label="Phân loại">
          {app.tags.map((tag) => (
            <span
              key={tag}
              className={clsx(
                "flex h-8 items-center rounded-full px-2 text-micro font-normal",
                tagColors[tag] ?? "bg-glass-inset/50 text-glass-muted",
              )}
            >
              {tag}
            </span>
          ))}
        </div>
        <div className="flex shrink-0 items-center gap-3">
          {secondary && (
            <button
              type="button"
              onClick={onSecondary}
              aria-label={`${installActions[secondary].label} ${app.name}`}
              className={clsx(
                "flex h-14 shrink-0 items-center justify-center gap-2 rounded-hu-pill px-5 text-micro font-normal outline-offset-4 focus-visible:outline-2",
                installActions[secondary].colors,
              )}
            >
              <Icon icon={installActions[secondary].icon} className="size-6" aria-hidden />
              {installActions[secondary].label}
            </button>
          )}
          <button
            type="button"
            onClick={onAction}
            aria-label={`${action.label} ${app.name}`}
            className={clsx(
              "flex h-14 shrink-0 items-center justify-center gap-2 rounded-hu-pill px-5 text-micro font-normal outline-offset-4 focus-visible:outline-2",
              action.colors,
            )}
          >
            <Icon icon={action.icon} className="size-6" aria-hidden />
            {action.label}
          </button>
        </div>
      </div>
    </article>
  );
}

type PendingAction = { app: HubApp; action: "install" | "update" | "uninstall" | "removeUpdates" };

type InstallPhase = "download" | "install" | "verify" | "done";

const installPhaseIndex: Record<InstallPhase, number> = {
  download: 0,
  install: 1,
  verify: 2,
  done: 3,
};

const installSteps = [
  { label: "Tải về", icon: "solar:download-minimalistic-linear" },
  { label: "Cài đặt", icon: "solar:box-linear" },
  { label: "Xác minh", icon: "solar:shield-check-linear" },
];

function InstallModal({
  app,
  mode,
  onDone,
  onCancel,
}: {
  app: HubApp;
  mode: "install" | "update";
  onDone: () => void;
  onCancel: () => void;
}) {
  const release = latestRelease(app);
  const total = release?.size ?? app.factory?.size ?? 48 * 1024 * 1024;
  const [phase, setPhase] = useState<InstallPhase>("download");
  const [progress, setProgress] = useState(0);
  const [speed, setSpeed] = useState(7.5);
  const phaseIndex = installPhaseIndex[phase];
  const title = mode === "update" ? `Cập nhật ${app.name}` : `Cài đặt ${app.name}`;

  useEffect(() => {
    if (phase !== "download") return;
    let current = 0;
    const timer = setInterval(() => {
      current = Math.min(100, current + 1.6 + Math.random() * 3.2);
      setProgress(current);
      setSpeed((value) => value * 0.7 + (6 + Math.random() * 6) * 0.3);
      if (current >= 100) clearInterval(timer);
    }, 90);
    return () => clearInterval(timer);
  }, [phase]);

  useEffect(() => {
    if (phase === "download" && progress >= 100) {
      const timer = setTimeout(() => setPhase("install"), 350);
      return () => clearTimeout(timer);
    }
    if (phase === "install") {
      const timer = setTimeout(() => setPhase("verify"), 1800);
      return () => clearTimeout(timer);
    }
    if (phase === "verify") {
      const timer = setTimeout(() => setPhase("done"), 1200);
      return () => clearTimeout(timer);
    }
  }, [phase, progress]);

  return (
    <Modal
      label={title}
      icon={<AppIcon app={app} />}
      title={title}
      subtitle={app.package}
      onClose={onCancel}
      footer={
        phase === "done" ? (
          <ModalButton variant="accent" onClick={onDone}>
            Xong
          </ModalButton>
        ) : (
          <ModalButton onClick={onCancel}>Huỷ</ModalButton>
        )
      }
    >
      <div role="list" aria-label="Các bước cài đặt" className="flex flex-col gap-2">
        {installSteps.map((step, index) => {
          const done = index < phaseIndex;
          const active = index === phaseIndex && phase !== "done";
          return (
            <Fragment key={step.label}>
              <div role="listitem" className="flex h-18 items-center gap-4">
                <span
                  className={clsx(
                    "flex size-12 shrink-0 items-center justify-center rounded-hu-pill",
                    done || active ? "bg-glass-tint" : "bg-glass-inset/50",
                  )}
                >
                  <Icon
                    icon={step.icon}
                    className={clsx(
                      "size-7 shrink-0",
                      done || active ? "text-accent-primary-ink" : "text-glass-muted",
                    )}
                    aria-hidden
                  />
                </span>
                <span className="text-micro text-glass-ink">{step.label}</span>
                <span className="ml-auto flex min-w-0 items-center gap-2 truncate text-micro text-accent-primary-ink">
                  {active && phase !== "download" && (
                    <Icon
                      icon="solar:refresh-linear"
                      className="size-6 shrink-0 animate-spin"
                      aria-hidden
                    />
                  )}
                  {active &&
                    (phase === "download" ? (
                      <span className="font-num">{Math.floor(progress)}%</span>
                    ) : phase === "install" ? (
                      "Đang cài đặt…"
                    ) : (
                      "Đang xác minh SHA-256…"
                    ))}
                  {done && (
                    <Icon
                      icon="solar:check-circle-bold"
                      width={28}
                      height={28}
                      className="shrink-0 text-accent-primary-ink"
                      aria-hidden
                    />
                  )}
                </span>
              </div>
              {index === 0 && phase === "download" && (
                <div className="ml-16 flex flex-col gap-2 pb-2">
                  <div
                    aria-hidden
                    className="h-2 w-full overflow-hidden rounded-full bg-glass-inset"
                  >
                    <div
                      className="h-full rounded-full bg-accent-primary-ink transition-all duration-150 ease-out"
                      style={{ width: `${progress}%` }}
                    />
                  </div>
                  <div className="flex items-center justify-between font-num text-micro text-glass-ink">
                    <span>
                      {formatSize((progress / 100) * total)} / {formatSize(total)}
                    </span>
                    <span>{speed.toFixed(1).replace(".", ",")} MB/s</span>
                  </div>
                </div>
              )}
            </Fragment>
          );
        })}
      </div>
      {phase === "done" && (
        <div
          role="status"
          className="mt-4 flex h-18 items-center gap-4 rounded-hu-tile bg-glass-tint px-4"
        >
          <Icon
            icon="solar:check-circle-bold"
            width={28}
            height={28}
            className="shrink-0 text-accent-primary-ink"
            aria-hidden
          />
          <span className="truncate text-micro text-accent-primary-ink">
            {mode === "update" ? "Đã cập nhật lên phiên bản mới nhất" : "Đã cài đặt lên xe"}
          </span>
        </div>
      )}
    </Modal>
  );
}

function UninstallModal({
  app,
  mode,
  onDone,
  onCancel,
}: {
  app: HubApp;
  mode: "uninstall" | "removeUpdates";
  onDone: () => void;
  onCancel: () => void;
}) {
  const [phase, setPhase] = useState<"confirm" | "removing">("confirm");

  useEffect(() => {
    if (phase !== "removing") return;
    const timer = setTimeout(onDone, 1400);
    return () => clearTimeout(timer);
  }, [phase, onDone]);

  return (
    <Modal
      label={`${installActions[mode].label} ${app.name}`}
      icon={<AppIcon app={app} />}
      title={`${installActions[mode].label} ${app.name}?`}
      subtitle={app.package}
      onClose={onCancel}
      footer={
        phase === "confirm" ? (
          <>
            <ModalButton onClick={onCancel}>Huỷ</ModalButton>
            <ModalButton
              variant="danger"
              icon="solar:trash-bin-trash-linear"
              onClick={() => setPhase("removing")}
            >
              {installActions[mode].label}
            </ModalButton>
          </>
        ) : undefined
      }
    >
      {phase === "confirm" ? (
        <p className="text-micro leading-normal text-glass-ink">
          {mode === "removeUpdates"
            ? "Ứng dụng sẽ trở về bản cài gốc đi kèm firmware hiện tại."
            : "Ứng dụng và toàn bộ dữ liệu của nó sẽ bị xoá khỏi xe."}
        </p>
      ) : (
        <div role="status" className="flex h-18 items-center gap-4 text-micro text-glass-ink">
          <Icon
            icon="solar:refresh-linear"
            className="size-7 shrink-0 animate-spin text-accent-primary-ink"
            aria-hidden
          />
          {mode === "removeUpdates" ? "Đang khôi phục bản gốc trên xe…" : "Đang gỡ cài đặt khỏi xe…"}
        </div>
      )}
    </Modal>
  );
}

function HubSkeleton() {
  return (
    <div className="grid grid-cols-3 gap-6 pb-8" aria-hidden>
      {Array.from({ length: 6 }, (_, index) => (
        <div
          key={index}
          className="flex min-h-64 animate-pulse flex-col gap-4 rounded-hu-tile bg-glass-surface p-6"
        >
          <div className="flex items-center gap-4">
            <div className="size-14 shrink-0 rounded-2xl bg-glass-inset" />
            <div className="flex min-w-0 flex-1 flex-col gap-2">
              <div className="h-6 w-2/3 rounded-full bg-glass-inset" />
              <div className="h-4 w-1/2 rounded-full bg-glass-inset" />
            </div>
          </div>
          <div className="h-4 w-full rounded-full bg-glass-inset" />
          <div className="h-4 w-4/5 rounded-full bg-glass-inset" />
          <div className="mt-auto flex h-14 items-center justify-end">
            <div className="h-14 w-36 rounded-hu-pill bg-glass-inset" />
          </div>
        </div>
      ))}
    </div>
  );
}

function HubPrototype() {
  const [apps, setApps] = useState<HubApp[] | null>(null);
  const [failed, setFailed] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);
  const [packageIntent, setPackageIntent] = useAtom(hubRequestedPackageAtom);
  const [requestedPackage, setRequestedPackage] = useState(packageIntent);
  const [query, setQuery] = useState(packageIntent ?? "");
  const [category, setCategory] = useState("Tất cả");
  const [scrolled, setScrolled] = useState(false);
  const [installStates, setInstallStates] = useAtom(hubInstallStatesAtom);
  const [pending, setPending] = useState<PendingAction | null>(null);

  useEffect(() => {
    if (!packageIntent) return;
    setRequestedPackage(packageIntent);
    setQuery(packageIntent);
    setCategory("Tất cả");
    setPackageIntent(null);
  }, [packageIntent, setPackageIntent]);

  useEffect(() => {
    const controller = new AbortController();
    setApps(null);
    setFailed(false);
    fetch(HUB_URL, { signal: controller.signal, cache: "no-cache" })
      .then(async (response) => {
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        return (await response.json()) as HubCatalog;
      })
      .then((catalog) => setApps(catalog.apps ?? []))
      .catch(() => {
        if (!controller.signal.aborted) setFailed(true);
      });
    return () => controller.abort();
  }, [reloadKey]);

  const catalog = apps ?? [];
  const categories = ["Tất cả", ...uniq(catalog.flatMap((app) => app.tags))];
  const filtered = catalog.filter(
    (app) =>
      (category === "Tất cả" || app.tags.includes(category)) &&
      matchesHubSearch(app, query, requestedPackage),
  );

  function resetFilters() {
    setQuery("");
    setCategory("Tất cả");
  }

  function retry() {
    setReloadKey((key) => key + 1);
  }

  function finishPending() {
    if (!pending) return;
    setInstallStates((current) => ({
      ...current,
      [pending.app.package]: pending.action === "uninstall" ? "available" : "installed",
    }));
    setPending(null);
  }
  return (
    <div className="flex h-full min-h-0 flex-col" data-prototype="hub-catalog">
      <StatusBar />
      <main className="flex min-h-0 flex-1 flex-col gap-4 px-8 pb-8">
        <div className="flex items-center gap-6">
          <div className="relative flex h-18 min-w-0 flex-1 items-center gap-4 rounded-hu-pill border border-glass-tint-border/60 bg-glass-surface px-6 focus-within:border-accent-primary-ink">
            <Icon
              icon="solar:magnifer-linear"
              className="size-7 shrink-0 text-glass-muted"
              aria-hidden
            />
            <input
              aria-label="Tìm ứng dụng trên Hub"
              placeholder="Tìm ứng dụng, tên gói..."
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Escape") setQuery("");
              }}
              className="h-full min-w-0 flex-1 bg-transparent text-caption text-glass-ink outline-none placeholder:text-glass-muted"
            />
            {query && (
              <button
                type="button"
                aria-label="Xóa tìm kiếm"
                onClick={() => setQuery("")}
                className="flex size-18 shrink-0 items-center justify-center rounded-hu-pill hover:bg-glass-inset"
              >
                <Icon icon="solar:close-circle-linear" className="size-7" />
              </button>
            )}
          </div>
        </div>
        <div
          className="flex shrink-0 items-center gap-6"
          role="group"
          aria-label="Phân loại ứng dụng"
        >
          {categories.map((item) => (
            <button
              type="button"
              key={item}
              aria-pressed={category === item}
              onClick={() => setCategory(item)}
              className="group flex h-18 items-center rounded-full text-micro font-normal"
            >
              <span
                className={clsx(
                  "flex h-12 items-center gap-3 rounded-full border px-6",
                  category === item
                    ? "border-accent-primary-ink bg-glass-tint text-accent-primary-ink"
                    : "border-glass-tint-border/60 bg-glass-surface text-glass-muted group-hover:bg-glass-surface-strong",
                )}
              >
                {item}
                <span className="font-num text-micro">
                  {item === "Tất cả"
                    ? catalog.length
                    : catalog.filter((app) => app.tags.includes(item)).length}
                </span>
              </span>
            </button>
          ))}
        </div>
        <div
          className="relative min-h-0 flex-1"
          style={{
            maskImage: scrolled
              ? "linear-gradient(to bottom, transparent, black calc(var(--spacing) * 12))"
              : undefined,
          }}
        >
          <div
            className="h-full overflow-y-auto overscroll-contain"
            aria-label="Danh sách ứng dụng"
            onScroll={(event) => setScrolled(event.currentTarget.scrollTop > 0)}
          >
            {failed ? (
              <div className="flex h-full flex-col items-center justify-center gap-6 rounded-hu-panel border border-glass-tint-border/50 bg-glass-surface">
                <Icon
                  icon="solar:cloud-cross-linear"
                  className="size-18 text-glass-muted"
                  aria-hidden
                />
                <h2 className="text-heading">Không tải được Hub</h2>
                <p className="text-caption text-glass-muted">Kiểm tra kết nối mạng rồi thử lại.</p>
                <button
                  type="button"
                  onClick={retry}
                  className="h-14 rounded-hu-pill bg-glass-tint px-6 text-micro font-normal text-accent-primary-ink"
                >
                  Thử lại
                </button>
              </div>
            ) : !apps ? (
              <HubSkeleton />
            ) : filtered.length ? (
              <div className="grid grid-cols-3 gap-6 pb-8">
                {filtered.map((app) => (
                  <AppCard
                    key={app.package}
                    app={app}
                    state={installStates[app.package] ?? "available"}
                    onAction={() => {
                      const state = installStates[app.package] ?? "available";
                      setPending({ app, action: cardActions(app, state).primary });
                    }}
                    onSecondary={() =>
                      setPending({ app, action: "removeUpdates" })
                    }
                  />
                ))}
              </div>
            ) : (
              <div className="flex h-full flex-col items-center justify-center gap-6 rounded-hu-panel border border-glass-tint-border/50 bg-glass-surface">
                <Icon
                  icon="solar:magnifer-linear"
                  className="size-18 text-glass-muted"
                  aria-hidden
                />
                <h2 className="text-heading">Không tìm thấy ứng dụng</h2>
                <p className="text-caption text-glass-muted">
                  Thử từ khóa khác hoặc bỏ bộ lọc phân loại.
                </p>
                <button
                  type="button"
                  onClick={resetFilters}
                  className="h-14 rounded-hu-pill bg-glass-tint px-6 text-micro font-normal text-accent-primary-ink"
                >
                  Xóa bộ lọc
                </button>
              </div>
            )}
          </div>
          {scrolled && (
            <div
              aria-hidden
              className="pointer-events-none absolute inset-x-0 top-0 h-8 backdrop-blur-sm"
              style={{ maskImage: "linear-gradient(to bottom, black, transparent)" }}
            />
          )}
        </div>
      </main>
      {pending &&
        (pending.action === "uninstall" || pending.action === "removeUpdates" ? (
          <UninstallModal
            key={pending.app.package}
            app={pending.app}
            mode={pending.action}
            onDone={finishPending}
            onCancel={() => setPending(null)}
          />
        ) : (
          <InstallModal
            key={pending.app.package}
            app={pending.app}
            mode={pending.action}
            onDone={finishPending}
            onCancel={() => setPending(null)}
          />
        ))}
    </div>
  );
}
