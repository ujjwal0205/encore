"use client";

import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";

import { useAuth } from "./auth-provider";

const ROLE_LABELS = {
  CUSTOMER: "Customer",
  ORGANIZER: "Organizer",
  ADMIN: "Admin",
} as const;

export function AccountDetails() {
  const auth = useAuth();

  if (auth.status !== "authenticated") {
    return null;
  }

  const { user } = auth;

  const rows = [
    { label: "Name", value: user.name },
    { label: "Email", value: user.email },
    { label: "Role", value: ROLE_LABELS[user.role] },
    {
      label: "Member since",
      value: new Intl.DateTimeFormat("en-IN", { dateStyle: "long" }).format(
        new Date(user.createdAt),
      ),
    },
  ];

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-xl">Your account</CardTitle>
        <CardDescription>Details from your Encore profile</CardDescription>
      </CardHeader>
      <CardContent>
        <dl className="grid gap-3 text-sm">
          {rows.map((row) => (
            <div key={row.label} className="grid grid-cols-3 gap-2">
              <dt className="text-muted-foreground">{row.label}</dt>
              <dd className="col-span-2 truncate">{row.value}</dd>
            </div>
          ))}
        </dl>
      </CardContent>
    </Card>
  );
}
