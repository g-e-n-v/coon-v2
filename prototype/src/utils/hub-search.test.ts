import { expect, test } from "bun:test";
import { matchesHubSearch } from "./hub-search";

const requested = "com.flyme.auto.keyserver";
const apps = [
  { package: requested, name: "AutoKeyServer", summary: "Phím vô lăng", tags: ["Hệ thống"] },
  { package: `${requested}.helper`, name: "Helper", summary: requested, tags: [] },
];

test("requested package matches only the exact app", () => {
  expect(apps.filter((app) => matchesHubSearch(app, requested, requested))).toEqual([apps[0]!]);
});

test("editing or clearing the prefill restores normal search", () => {
  expect(apps.filter((app) => matchesHubSearch(app, "keyserver", requested))).toHaveLength(2);
  expect(apps.filter((app) => matchesHubSearch(app, "", requested))).toHaveLength(2);
  expect(apps.filter((app) => matchesHubSearch(app, "phim vo lang", requested))).toEqual([apps[0]!]);
  expect(apps.filter((app) => matchesHubSearch(app, requested, null))).toHaveLength(2);
});
