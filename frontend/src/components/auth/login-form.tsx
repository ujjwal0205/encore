"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useState } from "react";
import { useForm } from "react-hook-form";

import { Button } from "@/components/ui/button";
import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { useCountdown } from "@/hooks/use-countdown";
import { ApiError } from "@/lib/api";
import { login } from "@/lib/auth-api";
import { type LoginInput, loginSchema } from "@/lib/auth-schema";

import { useAuth } from "./auth-provider";
import { FormField, FormMessage, fieldAria } from "./form-parts";
import { PasswordInput } from "./password-input";

export function LoginForm({ registered }: { registered: boolean }) {
  const auth = useAuth();
  const [formError, setFormError] = useState<string | null>(null);
  const cooldown = useCountdown();

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<LoginInput>({
    resolver: zodResolver(loginSchema),
    defaultValues: {
      email: "",
      password: "",
    },
  });

  async function onSubmit(values: LoginInput) {
    setFormError(null);

    try {
      const { accessToken } = await login(values);
      await auth.signIn(accessToken);
    } catch (error) {
      if (!(error instanceof ApiError)) {
        setFormError("Something went wrong. Please try again.");
        return;
      }

      if (error.status === 429) {
        cooldown.start(error.retryAfterSeconds ?? 60);
      }

      //400 Field errors
      const fields = Object.entries(error.fieldErrors);
      if (fields.length > 0) {
        for (const [field, message] of fields) {
          setError(field as keyof LoginInput, { message });
        }
      } else {
        setFormError(error.message);
      }
    }
  }

  const blocked = cooldown.secondsLeft > 0;

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-xl">Log in</CardTitle>
        <CardDescription>Welcome back to Encore</CardDescription>
      </CardHeader>
      <CardContent>
        {/* noValidate: browser ke apne popups nahi, Zod ke messages dikhao */}
        <form
          onSubmit={handleSubmit(onSubmit)}
          noValidate
          className="grid gap-4"
        >
          {registered && !formError && (
            <FormMessage tone="success">
              Account created. Please log in.
            </FormMessage>
          )}
          {formError && <FormMessage tone="error">{formError}</FormMessage>}

          <FormField id="email" label="Email" error={errors.email?.message}>
            <Input
              {...fieldAria("email", errors.email?.message)}
              type="email"
              autoComplete="email"
              {...register("email")}
            />
          </FormField>

          <FormField
            id="password"
            label="Password"
            error={errors.password?.message}
          >
            <PasswordInput
              {...fieldAria("password", errors.password?.message)}
              autoComplete="current-password"
              {...register("password")}
            />
          </FormField>

          <Button
            type="submit"
            size="lg"
            disabled={
              isSubmitting || blocked || auth.status === "authenticated"
            }
          >
            {blocked
              ? `Try again in ${cooldown.secondsLeft}s`
              : isSubmitting
                ? "Logging in…"
                : "Log in"}
          </Button>
        </form>
      </CardContent>
      <CardFooter className="justify-center text-sm text-muted-foreground">
        New to Encore?&nbsp;
        <Link
          href="/register"
          className="text-foreground underline-offset-4 hover:underline"
        >
          Create an account
        </Link>
      </CardFooter>
    </Card>
  );
}
