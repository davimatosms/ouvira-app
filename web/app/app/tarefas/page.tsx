import type { Metadata } from "next";
import { TasksView } from "@/components/app/TasksView";

export const metadata: Metadata = { title: "Tarefas · Ouvira" };

export default function TarefasPage() {
  return <TasksView />;
}
