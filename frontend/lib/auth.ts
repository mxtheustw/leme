import { cache } from "react";
import { redirect } from "next/navigation";
import { apiOrNull } from "./api";
import type { User } from "./types";

// cache(): layout e página pedem o usuário na mesma renderização, mas a API é chamada uma vez só.
export const getUser = cache(() => apiOrNull<User>("/api/me"));

export async function requireUser(): Promise<User> {
  const user = await getUser();
  if (!user) redirect("/login");
  return user;
}
