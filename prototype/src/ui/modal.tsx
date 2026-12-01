import { Icon } from "@iconify/react";
import { clsx } from "clsx";
import { useEffect, type ButtonHTMLAttributes, type ReactNode } from "react";

const modalButtonColors = {
  neutral:
    "bg-glass-tint text-glass-ink hover:bg-glass-tint-border/60 focus-visible:outline-glass-muted",
  accent:
    "bg-glass-tint text-accent-primary-ink hover:bg-glass-tint-border/60 focus-visible:outline-accent-primary-ink",
  danger:
    "bg-mode-sport/10 text-mode-sport-ink hover:bg-mode-sport/20 focus-visible:outline-mode-sport-ink dark:bg-mode-sport/20",
} as const;

type ModalButtonVariant = keyof typeof modalButtonColors;

export function ModalButton({
  variant = "neutral",
  icon,
  children,
  className,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ModalButtonVariant; icon?: string }) {
  return (
    <button
      type="button"
      className={clsx(
        "flex h-18 shrink-0 items-center justify-center gap-2 rounded-hu-pill px-8 text-micro font-normal outline-offset-4 focus-visible:outline-2",
        modalButtonColors[variant],
        className,
      )}
      {...props}
    >
      {icon && <Icon icon={icon} className="size-6 shrink-0" aria-hidden />}
      {children}
    </button>
  );
}

export function Modal({
  label,
  icon,
  title,
  subtitle,
  onClose,
  children,
  footer,
}: {
  label: string;
  icon?: ReactNode;
  title: ReactNode;
  subtitle?: ReactNode;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [onClose]);

  return (
    <div
      className="absolute inset-0 z-50 flex items-center justify-center bg-black/60 dark:bg-black/70"
      onClick={onClose}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={label}
        className="flex w-140 flex-col rounded-hu-panel border border-glass-tint-border/60 bg-modal-surface p-6 shadow-glass-lift backdrop-blur-xl"
        onClick={(event) => event.stopPropagation()}
      >
        <div className="flex items-center gap-4">
          {icon}
          <div className="min-w-0">
            <h2 className="line-clamp-2 text-caption text-glass-ink">{title}</h2>
            {subtitle && <p className="truncate text-micro text-glass-muted">{subtitle}</p>}
          </div>
        </div>
        <div aria-hidden className="my-4 h-px bg-glass-tint-border/70" />
        {children}
        {footer && <div className="mt-4 flex items-center justify-end gap-6">{footer}</div>}
      </div>
    </div>
  );
}
