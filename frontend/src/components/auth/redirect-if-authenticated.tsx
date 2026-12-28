"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useEffect } from "react";

import { safeNext } from "@/lib/safe-next";

import { useAuth } from "./auth-provider";

export function RedirectIfAuthenticated() {
  const auth = useAuth();
  const router = useRouter();
  const next = safeNext(useSearchParams().get("next"));

  useEffect(() => {
    if (auth.status === "authenticated") {
      router.replace(next);
    }
  }, [auth.status, next, router]);

  return null;
}
