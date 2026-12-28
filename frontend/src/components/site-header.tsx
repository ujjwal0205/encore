import Link from "next/link";
import { ThemeSwitcher } from "./theme-switcher";
import { EffectsToggle } from "./effects-toggle";
import { Button } from "./ui/button";

export function SiteHeader() {
  return (
    <header className="sticky top-0 z-40 border-b bg-background/80 backdrop-blur">
      <div className="mx-auto flex h-14 max-w-6xl items-center gap-6 px-4">
        <Link href="/" className="text-lg font-bold tracking-tight">
          Encore
        </Link>
        <nav className="flex items-center gap-4 text-sm text-muted-foreground">
          <Link href="/events" className="hover:text-foreground">
            Events
          </Link>
        </nav>
        <div className="ml-auto flex items-center gap-1">
          <ThemeSwitcher />
          <EffectsToggle />
          {/* 1.8 mein: logged in ho toh naam + Logout */}
          <Button asChild variant="outline" size="sm" className="ml-2">
            <Link href="/login">Log in</Link>
          </Button>
        </div>
      </div>
    </header>
  );
}
