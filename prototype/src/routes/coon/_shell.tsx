import { HuStage } from "@/components/hu-stage";
import { createFileRoute, Outlet } from "@tanstack/react-router";

export const Route = createFileRoute("/coon/_shell")({
  component: ShellLayout,
});

function ShellLayout() {
  return (
    <HuStage>
      <Outlet />
    </HuStage>
  );
}
