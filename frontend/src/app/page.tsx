import { BackendStatus } from "@/components/backend-status";

export default function Home() {
  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-6 p-8">
      <h1 className="text-4xl font-bold tracking-tight">Encore</h1>
      <p className="text-muted-foreground">Smart ticket booking</p>
      <BackendStatus />
    </main>
  );
}
