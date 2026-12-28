import type { Metadata } from "next";

import { AccountDetails } from "@/components/auth/account-details";

export const metadata: Metadata = {
  title: "Account · Encore",
};

export default function AccountPage() {
  return (
    <div className="mx-auto w-full max-w-lg p-4 sm:py-10">
      <AccountDetails />
    </div>
  );
}
