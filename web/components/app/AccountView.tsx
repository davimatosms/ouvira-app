"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Avatar, cx } from "@/components/ui/primitives";
import { ApiError, IS_DEMO, api } from "@/lib/api";
import { avisoEquipes } from "@/lib/excluirConta";
import { hoursText, initials } from "@/lib/format";
import type { Preferences } from "@/lib/types";
import { DAILY_LOW_MIN, dailyLeft } from "@/lib/usage";
import { useLoad } from "@/lib/useLoad";
import { useApp } from "./AppProvider";
import { CoachTrendsCard, IntegrationsCard, TeamsCard } from "./AccountExtras";
import { DownloadIcon, GoogleG, LogoutIcon, TrashIcon } from "./icons";
import { Button, Card, Modal, Notice, PageHeader, ProgressBar, SectionLabel, Spinner, Switch, inputClass } from "./ui";

// GET/PUT /api/me/preferences: aviso de reunião pronta, recapitulação por e-mail e resumo semanal.
const PREFS: { id: keyof Preferences; t: string; d: string }[] = [
  { id: "notifyEmail", t: "Avisar por e-mail quando a reunião ficar pronta", d: "Receba um link assim que o resumo estiver disponível." },
  { id: "recapEmail", t: "Recapitulação por e-mail", d: "Resumo, decisões e tarefas enviados logo depois de cada reunião." },
  { id: "weeklyEmail", t: "Resumo semanal", d: "Toda sexta às 17h, com as reuniões da semana, as decisões e as tarefas em aberto." },
];

const SECTIONS = [
  ["perfil", "Perfil"],
  ["uso", "Uso do mês"],
  ["preferencias", "Preferências"],
  ["integracoes", "Integrações"],
  ["equipes", "Equipes"],
  ["coach", "Coaching Trends"],
  ["privacidade", "Dados e privacidade"],
] as const;

export function AccountView() {
  const router = useRouter();
  const { me, logout } = useApp();
  const prefs = useLoad(() => api.getPreferences(), "preferencias");
  const consent = useLoad(() => api.getTrainingConsent(), "treino");
  const [delOpen, setDelOpen] = useState(false);
  const [allOpen, setAllOpen] = useState(false);
  const [confirm, setConfirm] = useState("");
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  // Só busca com o diálogo aberto, para pegar equipes criadas há pouco nesta mesma tela.
  const teams = useLoad(() => (delOpen ? api.listTeams() : Promise.resolve([])), `excluir-equipes|${delOpen}`);
  const teamWarning = teams.error
    ? "Se você é dono de uma equipe, excluir sua conta apaga a equipe também para os membros."
    : avisoEquipes(teams.data ?? []);

  async function setPref(k: keyof Preferences, v: boolean) {
    setError("");
    prefs.setData((p) => (p ? { ...p, [k]: v } : p));
    try {
      { const saved = await api.setPreferences({ [k]: v }); prefs.setData(() => saved); }
    } catch {
      prefs.setData((p) => (p ? { ...p, [k]: !v } : p));
      setError("Não foi possível salvar essa preferência. Tente de novo.");
    }
  }
  async function setTrain(v: boolean) {
    if (!consent.data) return;
    setError("");
    const before = consent.data;
    consent.setData((c) => (c ? { ...c, accepted: v } : c));
    try {
      { const saved = await api.setTrainingConsent(v, before.currentVersion); consent.setData(() => saved); }
    } catch {
      consent.setData(() => before);
      setError("Não foi possível salvar essa escolha. Tente de novo.");
    }
  }

  async function exportData() {
    setBusy("export");
    try {
      const list = await api.listAllMeetings();
      const full = await Promise.all(list.filter((x) => x.status === "DONE").map((x) => api.getMeeting(x.id)));
      const feedbacks = (await api.myFeedback()).map((f) => ({ nota: f.rating, texto: f.text, tela: f.context, data: f.createdAt }));
      const blob = new Blob([JSON.stringify({ exportadoEm: new Date().toISOString(), usuario: { nome: me?.name, email: me?.email }, reunioes: full, feedbacks }, null, 2)], { type: "application/json" });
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
    } catch (e) {
      // 409: a assinatura não foi cancelada; a API explica em PT-BR.
      setError(e instanceof ApiError && e.status === 409 ? e.message : "Não foi possível excluir a conta. Tente de novo ou fale com o suporte.");
      setBusy("");
    }
  }

  async function logoutAll() {
    setBusy("logoutAll");
    setError("");
    try {
      await api.logoutAll();
      router.replace("/entrar/");
    } catch (e) {
      // Erro: continua logado neste aparelho e pode tentar de novo.
      setError(e instanceof ApiError && e.status === 0 ? e.message : "Não foi possível sair de todos os dispositivos agora. Tente de novo em instantes.");
      setBusy("");
    }
  }

  const used = me?.usage.minutesUsed ?? 0;
  const limit = me?.usage.minutesLimit ?? 600;
  const pct = limit ? Math.min(100, Math.round((used / limit) * 100)) : 0;
  const todayLimit = me?.usage.dailyLimit ?? 0;
  const todayUsed = Math.min(todayLimit, me?.usage.minutesToday ?? 0);
  const todayLeft = dailyLeft(me);
  const month = new Date().toLocaleDateString("pt-BR", { month: "long", year: "numeric" });
  const next = new Date(new Date().getFullYear(), new Date().getMonth() + 1, 1).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }).replace(/\./g, "");
  const left = Math.max(0, 6 - confirm.length);
  const ok = confirm.trim().toLowerCase() === "excluir";
  const head = "flex items-center justify-between border-b border-line px-5 py-3";

  return (
    <div>
      <PageHeader title="Conta e uso" />
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[180px_minmax(0,900px)]">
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
                <p className="flex flex-wrap items-center gap-x-1.5 break-all text-[13px] text-ink-2">{me?.email}{IS_DEMO && <span className="inline-flex items-center gap-1 text-mute">· <GoogleG size={12} /> Entrou com Google</span>}</p>
              </div>
              <Button variant="secondary" onClick={() => void logout()}><LogoutIcon className="size-4" /> Sair</Button>
            </div>
            <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line px-5 py-3">
              <p className="text-[12px] text-mute">Quer rever o que a Ouvira faz ou conectar suas agendas e ferramentas?</p>
              <Link href="/app/boas-vindas/" className="text-[13px] font-semibold text-azul hover:underline">Ver as boas-vindas de novo</Link>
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
              <ProgressBar value={limit ? used / limit : 0} label="Minutos usados no mês" className="mt-3 h-1.5" />
              <p className="mt-3 text-[12px] text-mute">Restam {hoursText(Math.max(0, limit - used))} em {month}. Os minutos são contados pela duração do áudio enviado.</p>
              {todayLeft !== null && (
                <div className="mt-5 border-t border-line pt-4">
                  <div className="flex items-baseline justify-between">
                    <p className="text-[13px] font-semibold">Hoje</p>
                    <span className="text-[13px] text-ink-2">{todayUsed} de {todayLimit} min</span>
                  </div>
                  <ProgressBar value={todayLimit ? todayUsed / todayLimit : 0} label="Minutos usados hoje" className="mt-2 h-1.5" />
                  <p className={cx("mt-2 text-[12px]", todayLeft < DAILY_LOW_MIN ? "font-medium text-err" : "text-mute")}>
                    {todayLeft ? `Restam ${todayLeft} min hoje. ` : "Os minutos de hoje acabaram. "}O limite do dia recomeça à meia-noite (horário de Brasília).
                  </p>
                </div>
              )}
            </div>
          </Card>

          <Card id="preferencias" className="scroll-mt-20" aria-labelledby="pref-t">
            <div className={head}><h2 id="pref-t" className="text-[14px] font-semibold">Preferências</h2></div>
            <ul className="divide-y divide-line px-5">
              {PREFS.map((p) => (
                <li key={p.id} className="flex items-center justify-between gap-4 py-3.5">
                  <div>
                    <p className="text-[13px] font-medium">{p.t}</p>
                    <p className="text-[12px] text-mute">{p.d}</p>
                  </div>
                  {prefs.data ? <Switch checked={prefs.data[p.id]} onChange={(v) => void setPref(p.id, v)} label={p.t} /> : <Spinner />}
                </li>
              ))}
              <li className="flex items-center justify-between gap-4 py-3.5">
                <div className="max-w-[560px]">
                  <p className="text-[13px] font-medium">Permitir o uso das minhas reuniões para treinar IA (opcional)</p>
                  <p className="text-[12px] leading-[1.5] text-mute">Desligado por padrão. Se ligar, trechos das suas reuniões, sem nome e e-mail, podem ajudar a melhorar a transcrição em português. Sem a sua autorização, nada é usado para treinar IA. Você pode desligar quando quiser; ao desligar, suas reuniões saem do treino.{consent.data?.accepted && consent.data.acceptedAt ? ` Aceito em ${new Date(consent.data.acceptedAt).toLocaleDateString("pt-BR")}.` : ""}</p>
                </div>
                {consent.data ? <Switch checked={consent.data.accepted} onChange={(v) => void setTrain(v)} label="Permitir o uso das minhas reuniões para treinar IA" /> : <Spinner />}
              </li>
            </ul>
            {error && !delOpen && !allOpen && !busy && <Notice tone="error" className="m-5 mt-0">{error}</Notice>}
          </Card>

          <IntegrationsCard />
          <TeamsCard />
          <CoachTrendsCard />

          <Card id="privacidade" className="scroll-mt-20" aria-labelledby="perigo-t">
            <div className={head}><h2 id="perigo-t" className="text-[14px] font-semibold">Dados e privacidade</h2></div>
            <p className="px-5 pt-4 text-[12px] leading-[1.5] text-mute">O áudio das reuniões fica guardado na sua conta por 7 dias no plano Grátis e por 1 ano nos planos pagos (ouvir de novo é do Pro). Você pode apagar o áudio de uma reunião quando quiser, em qualquer plano (a transcrição continua), e ele é apagado de vez ao fim do prazo.</p>
            <div className="flex items-center justify-between gap-4 px-5 py-4">
              <div>
                <p className="text-[13px] font-medium">Exportar meus dados</p>
                <p className="text-[12px] text-mute">Baixe transcrições, resumos, decisões, tarefas e seus feedbacks em JSON. Seus dados são seus (LGPD).</p>
              </div>
              <Button variant="secondary" onClick={() => void exportData()} disabled={busy === "export"}>{busy === "export" ? <Spinner /> : <DownloadIcon className="size-4" />} Exportar</Button>
            </div>
            <div className="flex items-center justify-between gap-4 border-t border-line px-5 py-4">
              <div>
                <p className="text-[13px] font-medium">Sair de todos os dispositivos</p>
                <p className="text-[12px] text-mute">Encerra o acesso em todos os aparelhos e navegadores em que você entrou, inclusive neste. Útil se perdeu o celular ou entrou num computador emprestado.</p>
              </div>
              <Button variant="secondary" className="shrink-0" onClick={() => { setError(""); setAllOpen(true); }}><LogoutIcon className="size-4" /> Sair de todos</Button>
            </div>
            <div className="flex items-center justify-between gap-4 border-t border-line px-5 py-4">
              <div>
                <p className="text-[13px] font-medium text-err">Excluir conta</p>
                <p className="text-[12px] text-mute">Apaga perfil, reuniões, áudios guardados e transcrições em até 30 dias. Não dá para desfazer.</p>
              </div>
              <Button variant="dangerOutline" onClick={() => { setConfirm(""); setError(""); setDelOpen(true); }}><TrashIcon className="size-4" /> Excluir conta</Button>
            </div>
            {error && !delOpen && !allOpen && <Notice tone="error" className="m-5 mt-0">{error}</Notice>}
          </Card>
        </div>
      </div>

      <Modal open={allOpen} onClose={() => { setAllOpen(false); setError(""); }} title="Sair de todos os dispositivos?" width={460} closable={busy !== "logoutAll"}>
        <p className="-mt-2 text-[14px] leading-[1.55] text-ink-2">Você vai precisar entrar de novo em todos os aparelhos, inclusive neste.</p>
        {error && <Notice tone="error" className="mt-4">{error}</Notice>}
        <div className="mt-6 flex justify-end gap-2">
          <Button variant="secondary" onClick={() => { setAllOpen(false); setError(""); }} disabled={busy === "logoutAll"}>Cancelar</Button>
          <Button onClick={() => void logoutAll()} disabled={busy === "logoutAll"}>{busy === "logoutAll" ? <Spinner /> : <LogoutIcon className="size-4" />} Sair de todos</Button>
        </div>
      </Modal>

      <Modal open={delOpen} onClose={() => setDelOpen(false)} title="Excluir sua conta?" width={500} closable={busy !== "delete"}>
        <p className="-mt-3 mb-4 text-[13px] font-semibold text-err">Isso não pode ser desfeito.</p>
        <SectionLabel>O que será apagado</SectionLabel>
        <ul className="mt-3 flex flex-col gap-2.5 text-[13px]">
          {[["Todas as suas reuniões", "com áudios, transcrições, resumos e falantes nomeados"], ["Tarefas e decisões", "de todas as suas reuniões"], ["Links compartilhados", "deixam de funcionar na hora"], ["Preferências e seu perfil", "o login é desconectado"]].map(([t, d]) => (
            <li key={t} className="flex gap-2.5"><span aria-hidden className="mt-[7px] size-1 shrink-0 rounded-full bg-err" /><span><strong className="font-semibold">{t}</strong> <span className="text-ink-2">· {d}</span></span></li>
          ))}
        </ul>
        {teamWarning && <Notice tone="error" className="mt-4">{teamWarning}</Notice>}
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
