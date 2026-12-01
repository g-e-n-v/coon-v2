import { useState } from "react";
import { TopBarBlock } from "@/ui/top-bar-block";

const KINDS = ["connected", "disconnected", "off"] as const;
type Kind = (typeof KINDS)[number];

const SAMPLE = { ssid: "Coolray-5G", ip: "10.98.197.218" };

export function TopBarWifi() {
  const [kind, setKind] = useState<Kind>("connected");
  const next = () => setKind(KINDS[(KINDS.indexOf(kind) + 1) % KINDS.length]);

  if (kind === "connected") {
    return (
      <TopBarBlock icon="solar:wi-fi-linear" value={SAMPLE.ssid} sub={SAMPLE.ip} onClick={next} />
    );
  }
  if (kind === "off") {
    return <TopBarBlock icon="solar:wi-fi-linear" value="Đã tắt" muted onClick={next} />;
  }
  return <TopBarBlock icon="solar:wi-fi-linear" value="Chưa kết nối" muted onClick={next} />;
}
