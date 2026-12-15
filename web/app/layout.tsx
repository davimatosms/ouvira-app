import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";
import { bricolage } from "@/components/ui/fonts";
import { SITE_URL } from "@/lib/site";
import "./globals.css";

const inter = Inter({ subsets: ["latin"], variable: "--font-inter", display: "swap" });

const title = "Ouvira · Transcrição e resumo de reuniões em português";
const description =
  "Transcrição em português com quem falou o quê, resumo, decisões e tarefas. Sem bot entrando na sua call. Entre na lista do beta gratuito.";

// Métricas de uso (Umami, sem cookies). Só entra quando as duas variáveis existem no build.
const umamiSrc = process.env.NEXT_PUBLIC_UMAMI_SRC;
const umamiWebsiteId = process.env.NEXT_PUBLIC_UMAMI_WEBSITE_ID;

const ogAlt = "Ouvira: a reunião acabou. O resumo já está pronto.";

export const metadata: Metadata = {
  metadataBase: new URL(SITE_URL),
  title,
  description,
  applicationName: "Ouvira",
  robots: { index: true, follow: true, googleBot: { index: true, follow: true, "max-image-preview": "large", "max-snippet": -1 } },
  manifest: "/manifest.webmanifest",
  icons: {
    icon: [
      { url: "/icon.svg", type: "image/svg+xml" },
      { url: "/icon-32.png", sizes: "32x32", type: "image/png" },
      { url: "/icon-192.png", sizes: "192x192", type: "image/png" },
    ],
    apple: [{ url: "/apple-touch-icon.png", sizes: "180x180", type: "image/png" }],
  },
  openGraph: {
    type: "website",
    locale: "pt_BR",
    siteName: "Ouvira",
    title,
    description,
    url: "/",
    images: [{ url: "/og.png", width: 1200, height: 630, alt: ogAlt, type: "image/png" }],
  },
  twitter: {
    card: "summary_large_image",
    title,
    description,
    images: [{ url: "/og.png", width: 1200, height: 630, alt: ogAlt }],
  },
};

export const viewport: Viewport = {
  themeColor: "#F4F7FB",
  width: "device-width",
  initialScale: 1,
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR" className={`${inter.variable} ${bricolage.variable}`} suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: "document.documentElement.classList.add('js')" }} />
        {umamiSrc && umamiWebsiteId ? (
          <script defer src={umamiSrc} data-website-id={umamiWebsiteId} data-do-not-track="true" />
        ) : null}
      </head>
      <body>{children}</body>
    </html>
  );
}
