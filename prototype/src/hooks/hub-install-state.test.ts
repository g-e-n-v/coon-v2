import { expect, test } from "bun:test";
import { createStore } from "jotai";
import { hubInstallStatesAtom, hubRequestedPackageAtom, steeringReadyAtom } from "./hub-install-state";

test("Hub package intent is transient and can be consumed without changing installs", () => {
  const store = createStore();
  const installs = store.get(hubInstallStatesAtom);
  expect(store.get(hubRequestedPackageAtom)).toBeNull();
  store.set(hubRequestedPackageAtom, "com.flyme.auto.keyserver");
  expect(store.get(hubRequestedPackageAtom)).toBe("com.flyme.auto.keyserver");
  store.set(hubRequestedPackageAtom, null);
  expect(store.get(hubRequestedPackageAtom)).toBeNull();
  expect(store.get(hubInstallStatesAtom)).toBe(installs);
  expect(createStore().get(hubRequestedPackageAtom)).toBeNull();
});

test("steering requires the installed AutoKeyServer patch", () => {
  const store = createStore();
  expect(store.get(steeringReadyAtom)).toBe(false);
  store.set(hubInstallStatesAtom, { "other.package": "installed" });
  expect(store.get(steeringReadyAtom)).toBe(false);
  for (const state of ["update", "installed", "available"] as const) {
    store.set(hubInstallStatesAtom, { "com.flyme.auto.keyserver": state });
    expect(store.get(steeringReadyAtom)).toBe(state === "installed");
  }
});

test("shared stores react to installation and removal", () => {
  const store = createStore();
  const values: boolean[] = [];
  const unsubscribe = store.sub(steeringReadyAtom, () => {
    values.push(store.get(steeringReadyAtom));
  });
  store.set(hubInstallStatesAtom, { "com.flyme.auto.keyserver": "installed" });
  store.set(hubInstallStatesAtom, { "com.flyme.auto.keyserver": "available" });
  unsubscribe();
  expect(values).toEqual([true, false]);
});
