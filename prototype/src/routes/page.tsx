import { createFileRoute, Link } from "@tanstack/react-router";

export const Route = createFileRoute("/")({
  component: IndexPage,
});

function IndexPage() {
  return (
    <div className="flex flex-col gap-4 p-4">
      <Link className="underline text-blue-500" to="/coon">
        Coon Prototype
      </Link>

      <Link className="underline text-blue-500" to="/typography">
        Typography
      </Link>
    </div>
  );
}
