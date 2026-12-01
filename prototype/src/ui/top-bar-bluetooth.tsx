import { useState } from "react";
import { TopBarBlock } from "@/ui/top-bar-block";

const KINDS = ["connected", "disconnected"] as const;
type Kind = (typeof KINDS)[number];

const SAMPLE_DEVICE = "Galaxy_3395";

export function TopBarBluetooth() {
  const [kind, setKind] = useState<Kind>("connected");
  const next = () => setKind(KINDS[(KINDS.indexOf(kind) + 1) % KINDS.length]);

  if (kind === "connected") {
    return <TopBarBlock icon="solar:bluetooth-linear" value={SAMPLE_DEVICE} onClick={next} />;
  }
  return <TopBarBlock icon="solar:bluetooth-linear" value="Chưa kết nối" muted onClick={next} />;
}
