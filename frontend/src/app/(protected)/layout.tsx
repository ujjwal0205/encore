import { RequireAuth } from "@/components/auth/require-auth";

// (protected) group ke saare pages sirf logged-in users ke liye
export default function ProtectedLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return <RequireAuth>{children}</RequireAuth>;
}
