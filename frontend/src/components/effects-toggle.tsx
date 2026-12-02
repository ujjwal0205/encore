"use client";

import { setEffects, useEffects } from "@/lib/effects";
import { Button } from "./ui/button";
import { Zap, ZapOff } from "lucide-react";

export function EffectsToggle() {
  const effects = useEffects();
  const isLite = effects === "lite";

  return (
    <Button
      variant="ghost"
      size="icon"
      aria-label={isLite ? "Turn on full effects" : "Turn on lite mode"}
      aria-pressed={isLite}
      title={isLite ? "Lite mode: on" : "Lite mode: off"}
      onClick={() => setEffects(isLite ? "full" : "lite")}
    >
      {isLite ? <ZapOff /> : <Zap />}
    </Button>
  );
}
