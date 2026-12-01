import { deburr } from "lodash-es";

type SearchableApp = {
  package: string;
  name: string;
  summary: string;
  tags: string[];
};

export function matchesHubSearch(app: SearchableApp, query: string, requestedPackage: string | null) {
  if (requestedPackage && query === requestedPackage) return app.package === requestedPackage;
  return deburr([app.name, app.package, app.summary, ...app.tags].join(" "))
    .toLowerCase()
    .includes(deburr(query.trim()).toLowerCase());
}
