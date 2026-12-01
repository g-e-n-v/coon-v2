import { clsx } from "clsx";

type TileIconProps = {
  src: string;
  className?: string;
};

export function TileIcon({ src, className }: TileIconProps) {
  return (
    <span
      aria-hidden
      className={clsx("block h-12 w-12", className)}
      style={{
        backgroundColor: "currentColor",
        maskImage: `url(${src})`,
        maskRepeat: "no-repeat",
        maskPosition: "center",
        maskSize: "contain",
        WebkitMaskImage: `url(${src})`,
        WebkitMaskRepeat: "no-repeat",
        WebkitMaskPosition: "center",
        WebkitMaskSize: "contain",
      }}
    />
  );
}
