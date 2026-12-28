"use client";

import { useEffects } from "@/lib/effects";
import { ThemeProvider } from "next-themes";
import { useEffect } from "react";
import { AuthProvider } from "./auth/auth-provider";

// Effects ki value ko <html data-effects="..."> pe lagata hai, taaki CSS use kar sake.
// Kuch dikhata nahi (return null), sirf DOM pe attribute set karta hai.
function EffectsAttribute() {
  const effects = useEffects();

  useEffect(() => {
    document.documentElement.dataset.effects = effects;
  }, [effects]);

  return null;
}

// Saare app-wide providers ek jagah, layout.tsx mein use karne ke liye.
export function Providers({ children }: { children: React.ReactNode }) {
  return (
    <ThemeProvider
      attribute="class"
      themes={["light", "dark", "cinema"]}
      defaultTheme="dark"
      enableSystem={false}
      disableTransitionOnChange
    >
      <EffectsAttribute />
      <AuthProvider>{children}</AuthProvider>
    </ThemeProvider>
  );
}
