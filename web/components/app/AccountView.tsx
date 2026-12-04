"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { Avatar } from "@/components/ui/primitives";
import { IS_DEMO, api } from "@/lib/api";
import { hoursText, initials } from "@/lib/format";
import type { IntegrationId, Preferences } from "@/lib/types";
import { useApp } from "./AppProvider";
import { DownloadIcon, GoogleG, LogoutIcon, TrashIcon } from "./icons";
import { Button, Card, Modal, Notice, PageHeader, ProgressBar, SectionLabel, Spinner, Switch, inputClass } from "./ui";

// No modo real só "email" existe na API (notifyEmail); recapitulação, resumo semanal e treino de IA
// aparecem quando /api/me traz `preferences`. No demo, ficam no localStorage.
type PrefId = "email" | "emailRecap" | "emailWeekly" | "tarefas";
const PREFS: { id: PrefId; t: string; d: string; def: boolean }[] = [
  { id: "email", t: "Avisar por e-mail quando a reunião ficar pronta", d: "Receba um link assim que o resumo estiver disponível.", def: true },
  { id: "emailRecap", t: "Recapitulação por e-mail", d: "Resumo, decisões e tarefas enviados logo depois de cada reunião.", def: false },
  { id: "emailWeekly", t: "Resumo semanal de tarefas", d: "Toda segunda-feira, com o que vence na semana.", def: false },
  { id: "tarefas", t: "Gerar tarefas automaticamente", d: "A Ouvira sugere tarefas e responsáveis; você revisa.", def: true },
];
const INTEGRATIONS: Record<IntegrationId, string> = { notion: "Notion", trello: "Trello", slack: "Slack" };
const ROLES = { OWNER: "Dono", ADMIN: "Administrador", MEMBER: "Membro" } as const;

function readPrefs(): Record<string, boolean> {
  const out: Record<string, boolean> = Object.fromEntries(PREFS.map((p) => [p.id, p.def]));
  try {
    Object.assign(out, JSON.parse(window.localStorage.getItem("ouvira.prefs") ?? "{}"));
  } catch {}
  return out;
}

const SECTIONS = [
  ["perfil", "Perfil"],
  ["uso", "Uso do mês"],
  ["preferencias", "Preferências"],
  ["privacidade", "Dados e privacidade"],
] as const;

export function AccountView() {
  const router = useRouter();
  const { me, logout } = useApp();
  const [prefs, setPrefs] = useState<Record<string, boolean>>(() => (typeof window === "undefined" ? {} : readPrefs()));
  const [notifyOverride, setNotify] = useState<boolean | null>(null);
  const [remote, setRemote] = useState<Preferences>({});
  const notify = notifyOverride ?? me?.notifyEmail ?? true;
  const [delOpen, setDelOpen] = useState(false);
  const [confirm, setConfirm] = useState("");
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");

  // Ponto de extensão: os blocos abaixo só aparecem quando /api/me traz o dado.
  const serverPrefs = me?.preferences;
  const remoteValue = (k: keyof Preferences) => remote[k] ?? serverPrefs?.[k] ?? false;
  const hasTrain = !!serverPrefs && "trainAi" in serverPrefs;
  const hasRemote = (k: PrefId) => !IS_DEMO && !!serverPrefs && k in serverPrefs;
  const visible = (id: PrefId) => (IS_DEMO ? true : id === "email" || hasRemote(id));

  async function saveRemote(k: keyof Preferences, v: boolean) {
    const before = remoteValue(k);
    setRemote((r) => ({ ...r, [k]: v }));
    try {
      await api.setPreferences({ [k]: v });
    } catch {
      setRemote((r) => ({ ...r, [k]: before }));
      setError("Não foi possível salvar essa preferência. Tente de novo.");
    }
  }

  async function setPref(id: PrefId, v: boolean) {
    setError("");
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
    if (hasRemote(id)) return void saveRemote(id as keyof Preferences, v);
    const next = { ...readPrefs(), ...prefs, [id]: v };
    setPrefs(next);
    try {
      window.localStorage.setItem("ouvira.prefs", JSON.stringify(next));
    } catch {}
  }
  const prefValue = (p: (typeof PREFS)[number]) => (p.id === "email" && !IS_DEMO ? notify : hasRemote(p.id) ? !!remoteValue(p.id as keyof Preferences) : prefs[p.id] ?? p.def);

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
  const pct = limit ? Math.min(100, Math.round((used / limit) * 100)) : 0;
  const month = new Date().toLocaleDateString("pt-BR", { month: "long", year: "numeric" });
  const next = new Date(new Date().getFullYear(), new Date().getMonth() + 1, 1).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }).replace(/\./g, "");
  const left = Math.max(0, 6 - confirm.length);
  const ok = confirm.trim().toLowerCase() === "excluir";
  const head = "flex items-center justify-between border-b border-line px-5 py-3";

  return (
    <div>
      <PageHeader title="Conta e uso" />
      <div className="grid gap-6 lg:grid-cols-[180px_minmax(0,900px)]">
        <nav aria-label="Seções da conta" className="hidden flex-col gap-0.5 lg:flex">
          {SECTIONS.map(([id, label]) => (
            <a key={id} href={`#${id}`} className="flex h-[30px] items-center rounded-md px-2.5 text-[13px] font-medium text-ink-2 hover:bg-sand hover:text-ink">{label}</a>
          ))}
        </nav>
        <div className="flex flex-col gap-4">
          <Card id="perfil" className="scroll-mt-20" aria-label="Perfil">
            <div className="flex items-center gap-3.5 px-5 py-4">
              <Avatar letter={initials(me?.name ?? me?.email ?? "")} speaker={0} size={40} className="!bg-ceu !text-ink" />
              <div className="min-w-0 flex-1">
                <p className="truncate text-[15px] font-semibold">{me?.name ?? "Sem nome"}</p>
                <p className="flex items-center gap-1.5 truncate text-[13px] text-ink-2">{me?.email}{IS_DEMO && <span className="inline-flex items-center gap-1 text-mute">· <GoogleG size={12} /> Entrou com Google</span>}</p>
              </div>
              <Button variant="secondary" onClick={() => void logout()}><LogoutIcon className="size-4" /> Sair</Button>
            </div>
          </Card>

          <Card id="uso" className="scroll-mt-20" aria-labelledby="uso-t">
            <div className={head}>
              <h2 id="uso-t" className="text-[14px] font-semibold">Uso do mês</h2>
              <span className="text-[12px] text-mute">Renova em {next}</span>
            </div>
            <div className="px-5 py-5">
              <div className="flex items-baseline justify-between">
                <p className="text-[28px] font-semibold leading-none tracking-[-0.02em]">{hoursText(used)} <span className="text-[14px] font-normal text-ink-2">de {hoursText(limit)}</span></p>
                <span className="text-[14px] font-semibold">{pct}%</span>
              </div>
              <ProgressBar value={limit ? used / limit : 0} className="mt-3 h-1.5" />
              <p className="mt-3 text-[12px] text-mute">Restam {hoursText(Math.max(0, limit - used))} em {month}. Os minutos são contados pela duração do áudio enviado.</p>
            </div>
          </Card>

          <Card id="preferencias" className="scroll-mt-20" aria-labelledby="pref-t">
            <div className={head}><h2 id="pref-t" className="text-[14px] font-semibold">Preferências</h2></div>
            <ul className="divide-y divide-line px-5">
              {PREFS.filter((p) => visible(p.id)).map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-4 py-3.5">
                  <div>
                    <p className="text-[13px] font-medium">{p.t}</p>
                    <p className="text-[12px] text-mute">{p.d}</p>
                  </div>
                  <Switch checked={prefValue(p)} onChange={(v) => void setPref(p.id, v)} label={p.t} />
                </li>
              ))}
              {hasTrain && (
                <li className="flex items-center justify-between gap-4 py-3.5">
                  <div className="max-w-[560px]">
                    <p className="text-[13px] font-medium">Permitir o uso das minhas reuniões para treinar IA (opcional)</p>
                    <p className="text-[12px] leading-[1.5] text-mute">Desligado por padrão. Se ligar, trechos das suas reuniões, sem nome e e-mail, podem ajudar a melhorar a transcrição em português. Sem a sua autorização, nada é usado para treinar IA. Você pode desligar quando quiser.</p>
                  </div>
                  <Switch checked={!!remoteValue("trainAi")} onChange={(v) => void saveRemote("trainAi", v)} label="Permitir o uso das minhas reuniões para treinar IA" />
                </li>
              )}
            </ul>
            {error && !delOpen && !busy && <Notice tone="error" className="m-5 mt-0">{error}</Notice>}
          </Card>

          {!!me?.integrations?.length && (
            <Card aria-labelledby="int-t">
              <div className={head}><h2 id="int-t" className="text-[14px] font-semibold">Integrações</h2></div>
              <ul className="divide-y divide-line px-5">
                {me.integrations.map((i) => (
                  <li key={i.id} className="flex items-center justify-between gap-4 py-3.5">
                    <div>
                      <p className="text-[13px] font-medium">{INTEGRATIONS[i.id]}</p>
                      <p className="text-[12px] text-mute">{i.connected ? `Conectado${i.account ? ` · ${i.account}` : ""}` : "Não conectado"}</p>
                    </div>
                    <span className={i.connected ? "text-[12px] font-medium text-ok" : "text-[12px] text-mute"}>{i.connected ? "Ativo" : "Em breve"}</span>
                  </li>
                ))}
              </ul>
            </Card>
          )}

          {!!me?.teams?.length && (
            <Card aria-labelledby="eq-t">
              <div className={head}><h2 id="eq-t" className="text-[14px] font-semibold">Equipes</h2></div>
              <ul className="divide-y divide-line px-5">
                {me.teams.map((t) => (
                  <li key={t.id} className="flex items-center justify-between gap-4 py-3.5">
                    <p className="text-[13px] font-medium">{t.name}</p>
                    <p className="text-[12px] text-mute">{t.members ? `${t.members} pessoas` : ""}{t.members && t.role ? " · " : ""}{t.role ? ROLES[t.role] : ""}</p>
                  </li>
                ))}
              </ul>
            </Card>
          )}

          <Card id="privacidade" className="scroll-mt-20" aria-labelledby="perigo-t">
            <div className={head}><h2 id="perigo-t" className="text-[14px] font-semibold">Dados e privacidade</h2></div>
            <div className="flex items-center justify-between gap-4 px-5 py-4">
              <div>
                <p className="text-[13px] font-medium">Exportar meus dados</p>
                <p className="text-[12px] text-mute">Baixe transcrições, resumos, decisões e tarefas em JSON. Seus dados são seus (LGPD).</p>
              </div>
              <Button variant="secondary" onClick={() => void exportData()} disabled={busy === "export"}>{busy === "export" ? <Spinner /> : <DownloadIcon className="size-4" />} Exportar</Button>
            </div>
            <div className="flex items-center justify-between gap-4 border-t border-line px-5 py-4">
              <div>
                <p className="text-[13px] font-medium text-err">Excluir conta</p>
                <p className="text-[12px] text-mute">Apaga perfil, reuniões, áudios e transcrições em até 30 dias. Não dá para desfazer.</p>
              </div>
              <Button variant="dangerOutline" onClick={() => { setConfirm(""); setError(""); setDelOpen(true); }}><TrashIcon className="size-4" /> Excluir conta</Button>
            </div>
            {error && !delOpen && <Notice tone="error" className="m-5 mt-0">{error}</Notice>}
          </Card>
        </div>
      </div>

      <Modal open={delOpen} onClose={() => setDelOpen(false)} title="Excluir sua conta?" width={500} closable={busy !== "delete"}>
        <p className="-mt-3 mb-4 text-[13px] font-semibold text-err">Isso não pode ser desfeito.</p>
        <SectionLabel>O que será apagado</SectionLabel>
        <ul className="mt-3 flex flex-col gap-2.5 text-[13px]">
          {[["Todas as suas reuniões", "com áudios, transcrições, resumos e falantes nomeados"], ["Tarefas e decisões", "de todas as suas reuniões"], ["Links compartilhados", "deixam de funcionar na hora"], ["Preferências e seu perfil", "o login é desconectado"]].map(([t, d]) => (
            <li key={t} className="flex gap-2.5"><span aria-hidden className="mt-[7px] size-1 shrink-0 rounded-full bg-err" /><span><strong className="font-semibold">{t}</strong> <span className="text-ink-2">· {d}</span></span></li>
          ))}
        </ul>
        <p className="mt-4 text-[13px] text-ink-2">Quer guardar uma cópia antes? <button type="button" className="font-semibold text-azul-2 underline" onClick={() => void exportData()}>Exportar meus dados</button></p>
        <label className="mt-5 block">
          <span className="mb-1.5 block text-[13px] font-semibold">Digite <span className="text-err">excluir</span> para confirmar</span>
          <input value={confirm} onChange={(e) => setConfirm(e.target.value)} autoComplete="off" className={inputClass} />
        </label>
        <p className="mt-2 text-[12px] text-mute" aria-live="polite">{ok ? "Pronto, o botão foi liberado." : confirm && left > 0 ? `Faltam ${left} ${left === 1 ? "letra" : "letras"} para liberar o botão.` : "O botão só libera depois de digitar."}</p>
        {error && <Notice tone="error" className="mt-3">{error}</Notice>}
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" onClick={() => setDelOpen(false)} disabled={busy === "delete"}>Cancelar</Button>
          <Button variant="danger" disabled={!ok || busy === "delete"} onClick={() => void remove()}>{busy === "delete" ? <Spinner /> : null} Excluir minha conta</Button>
        </div>
      </Modal>
    </div>
  );
}
