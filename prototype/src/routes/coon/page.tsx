import { createFileRoute, redirect } from "@tanstack/react-router";

export const Route = createFileRoute("/coon/")({
  beforeLoad: () => {
    throw redirect({ to: "/coon/home" });
  },
});
