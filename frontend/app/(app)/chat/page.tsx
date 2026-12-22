import { redirect } from "next/navigation";
import { requireUser } from "@/lib/auth";
import { Chat } from "@/components/Chat";

export default async function ChatPage() {
  const user = await requireUser();
  // Sem chave da Anthropic no servidor o assistente não responde: volta para o Início
  if (!user.assistant) redirect("/");
  return <Chat firstName={user.name.split(" ")[0]} userId={user.id} />;
}
