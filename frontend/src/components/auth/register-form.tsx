"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import Link from "next/link";
import { useRouter } from "next/navigation";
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
import { ApiError } from "@/lib/api";
import { register as registerUser } from "@/lib/auth-api";
import { type RegisterInput, registerSchema } from "@/lib/auth-schema";

import { FormField, FormMessage, fieldAria } from "./form-parts";
import { PasswordInput } from "./password-input";

export function RegisterForm() {
  const router = useRouter();
  const [formError, setFormError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RegisterInput>({
    resolver: zodResolver(registerSchema),
    defaultValues: { name: "", email: "", password: "" },
  });

  async function onSubmit(values: RegisterInput) {
    setFormError(null);
    try {
      await registerUser(values);
      // URL mein email nahi daalte: history aur server logs mein chala jaata (PII)
      router.push("/login?registered=1");
    } catch (error) {
      if (!(error instanceof ApiError)) {
        setFormError("Something went wrong. Please try again.");
        return;
      }
      // 409: email pehle se hai. Ye email field ki galti hai, toh wahin dikhao
      if (error.status === 409) {
        setError("email", { message: error.message });
        return;
      }
      const fields = Object.entries(error.fieldErrors);
      if (fields.length > 0) {
        for (const [field, message] of fields) {
          setError(field as keyof RegisterInput, { message });
        }
      } else {
        setFormError(error.message);
      }
    }
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle className="text-xl">Create an account</CardTitle>
        <CardDescription>Book seats in a few taps</CardDescription>
      </CardHeader>
      <CardContent>
        <form
          onSubmit={handleSubmit(onSubmit)}
          noValidate
          className="grid gap-4"
        >
          {formError && <FormMessage tone="error">{formError}</FormMessage>}

          <FormField id="name" label="Name" error={errors.name?.message}>
            <Input
              {...fieldAria("name", errors.name?.message)}
              autoComplete="name"
              {...register("name")}
            />
          </FormField>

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
            {/* new-password: password manager strong password suggest karta hai */}
            <PasswordInput
              {...fieldAria("password", errors.password?.message)}
              autoComplete="new-password"
              {...register("password")}
            />
          </FormField>

          <Button type="submit" size="lg" disabled={isSubmitting}>
            {isSubmitting ? "Creating account…" : "Create account"}
          </Button>
        </form>
      </CardContent>
      <CardFooter className="justify-center text-sm text-muted-foreground">
        Already have an account?&nbsp;
        <Link
          href="/login"
          className="text-foreground underline-offset-4 hover:underline"
        >
          Log in
        </Link>
      </CardFooter>
    </Card>
  );
}
