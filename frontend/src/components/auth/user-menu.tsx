"use client";

import { CircleUser, LogOut, User } from "lucide-react";
import Link from "next/link";

import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

import { useAuth } from "./auth-provider";

export function UserMenu() {
  const auth = useAuth();

  if (auth.status === "loading") {
    // Button jitni khaali jagah, taaki header hile nahi
    return <div className="ml-2 h-7 w-16" aria-hidden />;
  }

  if (auth.status === "anonymous") {
    return (
      <Button asChild variant="outline" size="sm" className="ml-2">
        <Link href="/login">Log in</Link>
      </Button>
    );
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button variant="outline" size="sm" className="ml-2 max-w-40">
          <CircleUser />
          <span className="truncate">{auth.user.name}</span>
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end" className="w-52">
        <DropdownMenuLabel className="truncate font-normal text-muted-foreground">
          {auth.user.email}
        </DropdownMenuLabel>
        <DropdownMenuSeparator />
        <DropdownMenuItem asChild>
          <Link href="/account">
            <User />
            Account
          </Link>
        </DropdownMenuItem>
        {/* onSelect: mouse click aur keyboard (Enter) dono pe chalta hai */}
        <DropdownMenuItem
          variant="destructive"
          onSelect={() => void auth.signOut()}
        >
          <LogOut />
          Log out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
