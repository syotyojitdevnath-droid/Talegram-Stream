import { createFileRoute } from "@tanstack/react-router";
import { TalegramApp } from "@/components/talegram/app";

export const Route = createFileRoute("/")({
  validateSearch: (search: Record<string, unknown>) => ({
    in: search.in === "1" || search.in === 1 ? (1 as const) : undefined,
  }),
  component: Home,
});

function Home() {
  const { in: opened } = Route.useSearch();
  return <TalegramApp opened={opened === 1} />;
}
