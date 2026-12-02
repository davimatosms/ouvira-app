import type { CSSProperties } from "react";

/**
 * Marca Ouvira: símbolo "Fala e escuta" (metade cheia + anel aberto) e logotipo horizontal.
 * Usa currentColor: a cor vem da classe Tailwind (text-azul, text-ink, text-white...).
 * No logotipo completo o símbolo fica em terracota e o nome na cor atual (docs/ouvira.md, seção 7);
 * `mono` deixa tudo numa cor só (fundos escuros ou coloridos).
 */
const SIMBOLO = "M225.28 1.85A256 256 0 0 0 225.28 510.15ZM266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z";
const LOGO_SIMBOLO = "M39.6 0.33A45 45 0 0 0 39.6 89.67ZM46.8 0.04A45 45 0 0 1 46.8 89.96L46.8 69.23A24.3 24.3 0 0 0 46.8 20.77Z";
const LOGO_NOME = "M151.45 82.33Q141.88 82.33 134.33 77.88Q126.79 73.44 122.39 65.09Q118 56.74 118 45.02Q118 33.25 122.39 24.88Q126.79 16.51 134.33 12.06Q141.88 7.62 151.45 7.62Q160.97 7.62 168.51 12.06Q176.06 16.51 180.43 24.88Q184.8 33.25 184.8 45.02Q184.8 56.79 180.43 65.11Q176.06 73.44 168.51 77.88Q160.97 82.33 151.45 82.33ZM151.45 70.66Q160.33 70.66 166 64.06Q171.66 57.47 171.66 45.02Q171.66 32.52 166 25.91Q160.33 19.29 151.45 19.29Q142.51 19.29 136.8 25.91Q131.09 32.52 131.09 45.02Q131.09 57.42 136.8 64.04Q142.51 70.66 151.45 70.66ZM213.27 82.03Q204.82 82.03 199.69 76.66Q194.56 71.29 194.56 61.48L194.56 26.76L207.26 26.76L207.26 59.52Q207.26 64.99 210.12 68.12Q212.97 71.24 217.95 71.24Q223.03 71.24 226.3 67.97Q229.57 64.7 229.57 58.74L229.57 26.76L242.32 26.76L242.32 81.35L230.26 81.35L230.16 70.41Q225.28 82.03 213.27 82.03ZM269.27 81.35L248.96 26.76L262.53 26.76L272.5 56.45Q273.72 60.06 274.67 63.72Q275.62 67.39 276.55 71.1Q277.43 67.39 278.36 63.72Q279.28 60.06 280.5 56.45L290.42 26.76L303.89 26.76L283.48 81.35ZM310.49 81.35L310.49 26.76L323.18 26.76L323.18 81.35ZM316.83 19.05Q313.81 19.05 311.63 17.02Q309.46 14.99 309.46 12.06Q309.46 9.18 311.63 7.16Q313.81 5.13 316.83 5.13Q319.91 5.13 322.08 7.16Q324.26 9.18 324.26 12.06Q324.26 14.99 322.08 17.02Q319.91 19.05 316.83 19.05ZM334.66 81.35L334.66 26.76L346.96 26.76L346.96 35.89L347.55 35.89Q349.01 31.16 352.68 28.59Q356.34 26.03 361.03 26.03Q363.47 26.03 365.66 26.37L365.66 38.04Q364.88 37.84 363.12 37.62Q361.37 37.41 359.66 37.41Q354.34 37.41 350.85 40.7Q347.35 44 347.35 49.22L347.35 81.35ZM386.66 82.47Q381.49 82.47 377.34 80.59Q373.19 78.71 370.79 75.05Q368.4 71.39 368.4 66.02Q368.4 59.87 371.4 56.47Q374.41 53.08 379.17 51.54Q383.93 50 389.2 49.47Q396.33 48.68 399.5 48.02Q402.68 47.37 402.68 44.53L402.68 44.29Q402.68 40.29 400.24 38.06Q397.8 35.84 393.16 35.84Q388.37 35.84 385.54 37.94Q382.71 40.04 381.73 42.73L369.96 40.33Q372.36 33.11 378.63 29.59Q384.91 26.08 393.11 26.08Q396.97 26.08 400.9 26.98Q404.83 27.88 408.1 30.01Q411.37 32.13 413.37 35.77Q415.37 39.41 415.37 44.88L415.37 81.35L403.22 81.35L403.22 73.83L402.73 73.83Q400.92 77.35 396.97 79.91Q393.01 82.47 386.66 82.47ZM389.93 73.05Q395.79 73.05 399.28 69.68Q402.78 66.31 402.78 61.77L402.78 55.33Q401.9 56.01 399.65 56.52Q397.41 57.03 394.89 57.4Q392.38 57.77 390.72 58.01Q386.42 58.6 383.56 60.35Q380.7 62.11 380.7 65.87Q380.7 69.39 383.29 71.22Q385.88 73.05 389.93 73.05Z";

type Props = {
  variant?: "simbolo" | "completo";
  className?: string;
  style?: CSSProperties;
  /** Texto acessível; sem ele o logo é decorativo (aria-hidden). */
  title?: string;
  /** Logotipo completo numa cor só (símbolo e nome em currentColor). */
  mono?: boolean;
  /** Classe do símbolo no logotipo completo (padrão: text-azul). A landing usa a cor da direção D. */
  symbolClassName?: string;
  /** Símbolo em duas cores: a metade "escuta" (anel) recebe esta classe; a "fala" fica em currentColor. */
  listenClassName?: string;
};

const FALA = "M225.28 1.85A256 256 0 0 0 225.28 510.15Z";
const ESCUTA = "M266.24 0.2A256 256 0 0 1 266.24 511.8L266.24 393.86A138.24 138.24 0 0 0 266.24 118.14Z";

export function Logo({ variant = "simbolo", className, style, title, mono, symbolClassName, listenClassName }: Props) {
  const a11y = title ? { role: "img" as const, "aria-label": title } : { "aria-hidden": true as const };
  if (variant === "completo") {
    if (!mono) listenClassName ??= "text-azul";
    return (
      <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 415.37 90" fill="currentColor" className={className} style={style} {...a11y}>
        {listenClassName ? (
          <>
            <path d={LOGO_SIMBOLO.slice(0, LOGO_SIMBOLO.indexOf("M", 1))} className={symbolClassName} />
            <path d={LOGO_SIMBOLO.slice(LOGO_SIMBOLO.indexOf("M", 1))} className={listenClassName} />
          </>
        ) : (
          <path d={LOGO_SIMBOLO} fillRule="evenodd" className={mono ? undefined : (symbolClassName ?? "text-azul")} />
        )}
        <path d={LOGO_NOME} />
      </svg>
    );
  }
  return (
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" fill="currentColor" className={className} style={style} {...a11y}>
      {listenClassName ? (
        <>
          <path d={FALA} />
          <path d={ESCUTA} className={listenClassName} fill="currentColor" />
        </>
      ) : (
        <path d={SIMBOLO} fillRule="evenodd" />
      )}
    </svg>
  );
}

/** Símbolo com pulso sutil de opacidade, para estados de carregamento. Respeita prefers-reduced-motion. */
export function LogoLoading({ className }: { className?: string }) {
  return <Logo className={`logo-pulse ${className ?? "size-10 text-ink"}`} listenClassName="text-azul" />;
}

/** Ícone de app: squircle navy com a fala em branco e a escuta em azul, ocupando 56% da largura. */
export function AppIcon({ className }: { className?: string }) {
  return (
    <span aria-hidden className={`grid place-items-center rounded-[28%] bg-navy text-white ${className ?? "size-14"}`}>
      <Logo className="size-[56%]" listenClassName="text-azul" />
    </span>
  );
}
