"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Avatar } from "@/components/ui/primitives";
import { IS_DEMO, api } from "@/lib/api";
import { hoursText, initials } from "@/lib/format";
import { useApp } from "./AppProvider";
import { AlertIcon, DownloadIcon, GoogleG, LogoutIcon } from "./icons";
import { Button, Modal, Notice, PageHeader, ProgressBar, Spinner, Switch, inputClass } from "./ui";

// Só "email" existe na API (notifyEmail); as outras ficam no modo demo até o backend ter.
const PREFS = [
  { id: "email", t: "Me avisar por e-mail quando a reunião ficar pronta", d: "Receba um link assim que o resumo estiver disponível.", def: true },
  { id: "semanal", t: "Resumo semanal de tarefas", d: "Toda segunda-feira, com o que vence na semana.", def: false },
  { id: "tarefas", t: "Gerar tarefas automaticamente", d: "A Ouvira sugere tarefas e responsáveis; você revisa.", def: true },
] as const;

function readPrefs(): Record<string, boolean> {
  const out: Record<string, boolean> = Object.fromEntries(PREFS.map((p) => [p.id, p.def]));
  try {
    Object.assign(out, JSON.parse(window.localStorage.getItem("ouvira.prefs") ?? "{}"));
  } catch {}
  return out;
}

export function AccountView() {
  const router = useRouter();
  const { me, logout } = useApp();
  const [prefs, setPrefs] = useState<Record<string, boolean>>(() => (typeof window === "undefined" ? {} : readPrefs()));
  const [notifyOverride, setNotify] = useState<boolean | null>(null);
  const notify = notifyOverride ?? me?.notifyEmail ?? true;
  const [delOpen, setDelOpen] = useState(false);
  const [confirm, setConfirm] = useState("");
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");

  async function setPref(id: string, v: boolean) {
    if (id === "email" && !IS_DEMO) {
      const before = notify;
      setNotify(v);
      try {
        await api.setNotifyEmail(v);
      } catch {
        setNotify(before);
        setError("Não foi possível salvar essa preferência. Tente de novo.");
      }
      return;
    }
    const next = { ...readPrefs(), ...prefs, [id]: v };
    setPrefs(next);
    try {
      window.localStorage.setItem("ouvira.prefs", JSON.stringify(next));
    } catch {}
  }

  async function exportData() {
    setBusy("export");
    try {
      const list = await api.listMeetings();
      const full = await Promise.all(list.filter((x) => x.status === "DONE").map((x) => api.getMeeting(x.id)));
      const blob = new Blob([JSON.stringify({ exportadoEm: new Date().toISOString(), usuario: { nome: me?.name, email: me?.email }, reunioes: full }, null, 2)], { type: "application/json" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "ouvira-meus-dados.json";
      a.click();
      URL.revokeObjectURL(url);
    } catch {
      setError("Não foi possível exportar agora. Tente de novo.");
    }
    setBusy("");
  }

  async function remove() {
    setBusy("delete");
    try {
      await api.deleteAccount();
      router.replace("/entrar/");
    } catch {
      setError("Não foi possível excluir a conta. Tente de novo ou fale com o suporte.");
      setBusy("");
    }
  }

  const used = me?.usage.minutesUsed ?? 0;
  const limit = me?.usage.minutesLimit ?? 600;
  const month = new Date().toLocaleDateString("pt-BR", { month: "long", year: "numeric" });
  const left = Math.max(0, 6 - confirm.length);
  const ok = confirm.trim().toLowerCase() === "excluir";

  return (
    <div>
      <PageHeader title="Conta" />
      <div className="grid gap-6 lg:grid-cols-[1.1fr_1fr]">
        <div className="flex flex-col gap-6">
          <section className="rounded-[24px] border border-line bg-white p-6 shadow-soft" aria-label="Perfil">
            <div className="flex items-center gap-4">
              <Avatar letter={initials(me?.name ?? me?.email ?? "")} speaker={0} size={64} />
              <div className="min-w-0 flex-1">
                <p className="truncate text-[20px] font-extrabold">{me?.name ?? "Sem nome"}</p>
                <p className="truncate text-[14px] text-mute">{me?.email}</p>
                {IS_DEMO && <p className="mt-1 inline-flex items-center gap-1.5 text-[12px] font-semibold text-ink-2"><GoogleG size={14} /> Conta Google</p>}
              </div>
              <Button variant="secondary" size="sm" onClick={() => void logout()}><LogoutIcon className="size-4" /> Sair</Button>
            </div>
          </section>
          <section className="rounded-[24px] border border-line bg-white p-6 shadow-soft" aria-labelledby="pref-t">
            <h2 id="pref-t" className="mb-2 text-[18px] font-extrabold tracking-[-0.02em]">Preferências</h2>
            <ul className="divide-y divide-line">
              {PREFS.filter((p) => IS_DEMO || p.id === "email").map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-4 py-4">
                  <div>
                    <p className="text-[15px] font-semibold">{p.t}</p>
                    <p className="text-[13px] text-mute">{p.d}</p>
                  </div>
                  <Switch checked={p.id === "email" && !IS_DEMO ? notify : prefs[p.id] ?? p.def} onChange={(v) => void setPref(p.id, v)} label={p.t} />
                </li>
              ))}
            </ul>
            {error && !delOpen && !busy && <Notice tone="error" className="mt-3">{error}</Notice>}
          </section>
        </div>
        <div className="flex flex-col gap-6">
          <section className="rounded-[24px] border border-line bg-white p-6 shadow-soft" aria-labelledby="uso-t">
            <div className="flex items-baseline justify-between">
              <h2 id="uso-t" className="text-[18px] font-extrabold tracking-[-0.02em]">Uso do mês</h2>
              <span className="text-[13px] capitalize text-mute">{month}</span>
            </div>
            <p className="mt-4 text-[40px] font-extrabold leading-none tracking-[-0.03em]">
              {hoursText(used)} <span className="text-[18px] font-medium text-mute">de {hoursText(limit)}</span>
            </p>
            <ProgressBar value={limit ? used / limit : 0} className="mt-4" />
            <p className="mt-3 text-[14px] text-ink-2">Restam {hoursText(Math.max(0, limit - used))} neste mês. O contador zera no dia 1º.</p>
          </section>
          <section className="rounded-[24px] border border-[#F2B8B8] bg-white p-6 shadow-soft" aria-labelledby="perigo-t">
            <h2 id="perigo-t" className="flex items-center gap-2 text-[18px] font-extrabold tracking-[-0.02em] text-[#B91C1C]"><AlertIcon className="size-5" /> Zona de perigo</h2>
            <p className="mt-1 text-[14px] text-ink-2">Seus dados são seus (LGPD). Exporte tudo ou apague quando quiser.</p>
            <div className="mt-5 flex items-center justify-between gap-4 border-t border-line pt-5">
              <div>
                <p className="text-[15px] font-semibold">Exportar meus dados</p>
                <p className="text-[13px] text-mute">Baixe transcrições, resumos, decisões e tarefas em JSON.</p>
              </div>
              <Button variant="secondary" size="sm" onClick={() => void exportData()} disabled={busy === "export"}>{busy === "export" ? <Spinner /> : <DownloadIcon className="size-4" />} Exportar</Button>
            </div>
            <div className="mt-5 flex items-center justify-between gap-4 border-t border-line pt-5">
              <div>
                <p className="text-[15px] font-semibold text-[#B91C1C]">Excluir conta</p>
                <p className="text-[13px] text-mute">Apaga reuniões, transcrições, resumos e tarefas em até 30 dias. Não dá para desfazer.</p>
              </div>
              <Button variant="dangerOutline" size="sm" onClick={() => { setConfirm(""); setError(""); setDelOpen(true); }}>Excluir conta</Button>
            </div>
            {error && !delOpen && <Notice tone="error" className="mt-4">{error}</Notice>}
          </section>
        </div>
      </div>

      <Modal open={delOpen} onClose={() => setDelOpen(false)} title="Excluir sua conta?" width={500} closable={busy !== "delete"}>
        <p className="-mt-3 mb-4 text-[14px] font-semibold text-[#B91C1C]">Isso não pode ser desfeito.</p>
        <p className="text-[12px] font-bold uppercase tracking-[0.1em] text-mute">O que será apagado</p>
        <ul className="mt-3 flex flex-col gap-3 text-[14px]">
          {[["Todas as suas reuniões", "com transcrições, resumos e falantes nomeados"], ["Tarefas e decisões", "de todas as suas reuniões"], ["Links compartilhados", "deixam de funcionar na hora"], ["Preferências e seu perfil", "o login é desconectado"]].map(([t, d]) => (
            <li key={t} className="flex gap-3"><span aria-hidden className="mt-2 size-2 shrink-0 rounded-full bg-[#B91C1C]" /><span><strong>{t}</strong> <span className="text-ink-2">· {d}</span></span></li>
          ))}
        </ul>
        <p className="mt-4 text-[14px] text-ink-2">Quer guardar uma cópia antes? <button type="button" className="font-bold text-terra-dark underline" onClick={() => void exportData()}>Exportar meus dados</button></p>
        <label className="mt-5 block">
          <span className="mb-2 block text-[14px] font-bold">Digite <span className="text-[#B91C1C]">excluir</span> para confirmar</span>
          <input value={confirm} onChange={(e) => setConfirm(e.target.value)} autoComplete="off" className={inputClass} />
        </label>
        <p className="mt-2 text-[13px] text-mute" aria-live="polite">{ok ? "Pronto, o botão foi liberado." : confirm && left > 0 ? `Faltam ${left} ${left === 1 ? "letra" : "letras"} para liberar o botão.` : "O botão só libera depois de digitar."}</p>
        {error && <Notice tone="error" className="mt-3">{error}</Notice>}
        <div className="mt-6 flex justify-end gap-3">
          <Button variant="ghost" onClick={() => setDelOpen(false)} disabled={busy === "delete"}>Cancelar</Button>
          <Button variant="danger" disabled={!ok || busy === "delete"} onClick={() => void remove()}>{busy === "delete" ? <Spinner /> : null} Excluir minha conta</Button>
        </div>
      </Modal>
    </div>
  );
}
