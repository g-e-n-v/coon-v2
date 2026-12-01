import { atom } from "jotai";
import { atomWithStorage } from "jotai/utils";

export const hubRequestedPackageAtom = atom<string | null>(null);

export type InstallState = "available" | "installed" | "update";

export const hubInstallStatesAtom = atomWithStorage<Record<string, InstallState>>(
  "coon-prototype-hub-install-states",
  {
    "app.revanced.android.gms": "installed",
    "app.revanced.android.youtube": "update",
    "com.flyme.auto.keyserver": "update",
  },
  undefined,
  { getOnInit: true },
);

export const steeringReadyAtom = atom(
  (get) => get(hubInstallStatesAtom)["com.flyme.auto.keyserver"] === "installed",
);
