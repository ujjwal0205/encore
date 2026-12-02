// Ye component browser mein chalega: useState, useEffect, onClick chahiye
"use client";

import { useEffect, useState } from "react";

import { Button } from "@/components/ui/button";

// Union type: status sirf in teen mein se ek ho sakta hai (Java enum jaisa)
type Status = "checking" | "up" | "down";

// Record<K, V> = har Status ke liye ek value zaroori. Koi bhool gaye toh TS error
const LABELS: Record<Status, string> = {
  checking: "Checking...",
  up: "UP",
  down: "DOWN",
};

const COLORS: Record<Status, string> = {
  checking: "bg-muted-foreground",
  up: "bg-green-500",
  down: "bg-destructive",
};

// Rewrite ke through backend ki health poochho. Kabhi throw nahi karta:
// har galti ka matlab "down" hai.
async function fetchStatus(): Promise<Status> {
  try {
    // 'no-store' = purana cached jawab nahi, har baar asli check
    const response = await fetch("/api/health", { cache: "no-store" });
    // 503 (DB down) ya 500 (backend band) -> down
    if (!response.ok) {
      return "down";
    }
    const body: { status?: string } = await response.json();
    return body.status === "UP" ? "up" : "down";
  } catch {
    // Network hi fail ho gaya
    return "down";
  }
}

export function BackendStatus() {
  // Pehli render pe "checking"; isliye effect mein dobara set nahi karna padta
  const [status, setStatus] = useState<Status>("checking");

  // Button click: pehle "checking" dikhao, phir asli result
  async function check() {
    setStatus("checking");
    setStatus(await fetchStatus());
  }

  // [] = sirf pehli baar, component screen pe aane ke baad
  useEffect(() => {
    fetchStatus().then(setStatus);
  }, []);

  return (
    <div className="flex items-center gap-4 rounded-lg border p-4">
      {/* Rangeen dot. aria-hidden: screen reader text padhega, dot nahi */}
      <span
        className={`size-3 rounded-full ${COLORS[status]}`}
        aria-hidden="true"
      />
      <p className="text-sm">
        Backend: <span className="font-medium">{LABELS[status]}</span>
      </p>
      <Button
        variant="outline"
        size="sm"
        onClick={check}
        disabled={status === "checking"}
      >
        Check again
      </Button>
    </div>
  );
}
