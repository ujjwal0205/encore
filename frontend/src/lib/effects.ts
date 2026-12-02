import { useSyncExternalStore } from "react";

export type Effects = "full" | "lite";

const STORAGE_KEY = "encore-effects";
const REDUCED_MOTION = "(prefers-reduced-motion: reduce)";

// Jo components is value ko sun rahe hain, unke "badlav hua" callbacks

const listeners = new Set<() => void>();

function subscribe(onChange: () => void) {
  listeners.add(onChange);
  const media = window.matchMedia(REDUCED_MOTION);
  media.addEventListener("change", onChange); //OS setting badli
  window.addEventListener("storage", onChange); //localStorage badla

  return () => {
    listeners.delete(onChange);
    media.removeEventListener("change", onChange);
    window.removeEventListener("storage", onChange);
  };
}

//Browser mein abhi ki value
function getSnapshot(): Effects {
  const saved = window.localStorage.getItem(STORAGE_KEY) as Effects | null;
  if (saved === "full" || saved === "lite") {
    return saved;
  }

  return window.matchMedia(REDUCED_MOTION).matches ? "lite" : "full";
}

// Server pe localStorage/OS nahi hote, isliye ek fixed value.
// React hydration ke waqt bhi yahi leta hai, isliye mismatch nahi hota.
function getServerSnapshot(): Effects {
  return "full";
}

export function setEffects(effects: Effects) {
  window.localStorage.setItem(STORAGE_KEY, effects);
  listeners.forEach((listener) => listener());
}

//Koi bhi component: const effects = useEffects();
export function useEffects(): Effects {
  return useSyncExternalStore(subscribe, getSnapshot, getServerSnapshot);
}
