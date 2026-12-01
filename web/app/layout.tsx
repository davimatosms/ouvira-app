import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";
import "./globals.css";

const inter = Inter({ subsets: ["latin"], variable: "--font-inter", display: "swap" });

const title = "Ouvira · Transcrição e resumo de reuniões em português";
const description =
  "Transcrição em português com quem falou o quê, resumo, decisões e tarefas. Sem bot entrando na sua call. Entre na lista do beta gratuito.";

export const metadata: Metadata = {
  metadataBase: new URL("https://ouvira.app"),
  title,
  description,
  applicationName: "Ouvira",
  manifest: "/manifest.webmanifest",
  icons: {
    icon: [
      { url: "/icon.svg", type: "image/svg+xml" },
      { url: "/icon-32.png", sizes: "32x32", type: "image/png" },
      { url: "/icon-192.png", sizes: "192x192", type: "image/png" },
    ],
    apple: [{ url: "/apple-touch-icon.png", sizes: "192x192" }],
  },
  openGraph: {
    type: "website",
    locale: "pt_BR",
    siteName: "Ouvira",
    title,
    description,
    url: "/",
    images: [{ url: "/icon-512.png", width: 512, height: 512, alt: "Ouvira" }],
  },
  twitter: { card: "summary", title, description, images: ["/icon-512.png"] },
};

export const viewport: Viewport = {
  themeColor: "#FAF7F2",
  width: "device-width",
  initialScale: 1,
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR" className={inter.variable} suppressHydrationWarning>
      <head>
        <script dangerouslySetInnerHTML={{ __html: "document.documentElement.classList.add('js')" }} />
      </head>
      <body>{children}</body>
    </html>
  );
}
