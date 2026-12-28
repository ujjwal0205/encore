import { RedirectIfAuthenticated } from "@/components/auth/redirect-if-authenticated";
import { Suspense } from "react";

// (auth) route group: URL mein nahi aata (/login hi rahega). Sirf ye layout share karta hai
export default function AuthLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <div className="flex flex-1 items-center justify-center p-4">
      <Suspense fallback={null}>
        <RedirectIfAuthenticated />
      </Suspense>
      <div className="w-full max-w-sm">{children}</div>
    </div>
  );
}
