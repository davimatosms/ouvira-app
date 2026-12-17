/**
 * Aviso enquanto o Google não verifica o app (escopo da agenda é sensível, ver #346): a tela de consentimento
 * mostra "O Google não verificou este app". Sai quando a verificação sair.
 */
export function GoogleUnverifiedNote({ className = "" }: { className?: string }) {
  return (
    <p className={`text-[12px] leading-[1.5] text-mute ${className}`}>
      Ao conectar o Google Agenda, o Google pode avisar que <strong className="font-semibold text-ink-2">não verificou o app</strong>. A verificação do Ouvira está em andamento. Para seguir, clique em <strong className="font-semibold text-ink-2">Avançado</strong> e depois em <strong className="font-semibold text-ink-2">Acessar ouvira.app</strong>.
    </p>
  );
}
