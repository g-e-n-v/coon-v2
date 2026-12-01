import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/coon/_shell/vehicle-info")({
  component: () => <div className="flex-1" />,
});
