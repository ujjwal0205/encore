import { apiFetch } from "./api";
import type { LoginInput, RegisterInput } from "./auth-schema";

export type TokenResponse = {
  accessToken: string;
  tokenType: string;
  expiresIn: number;
};

export type UserResponse = {
  id: string;
  email: string;
  name: string;
  role: "CUSTOMER" | "ORGANIZER" | "ADMIN";
  createdAt: string;
};

export function login(input: LoginInput) {
  return apiFetch<TokenResponse>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify(input),
  });
}

export function register(input: RegisterInput) {
  return apiFetch<UserResponse>("/api/auth/register", {
    method: "POST",
    body: JSON.stringify(input),
  });
}
