import { TypographySpecimen } from "@/components/typography-specimen";
import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/typography/")({
  component: RouteComponent,
});

function RouteComponent() {
  return <TypographySpecimen />;
}
