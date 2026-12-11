import { requireUser } from "@/lib/auth";
import { Chat } from "@/components/Chat";

export default async function ChatPage() {
  const user = await requireUser();
  return <Chat firstName={user.name.split(" ")[0]} userId={user.id} />;
}
