import type { Metadata, Viewport } from "next";
import { Faq } from "@/components/landing/Faq";
import { FinalCta } from "@/components/landing/FinalCta";
import { Footer } from "@/components/landing/Footer";
import { Hero } from "@/components/landing/Hero";
import { Landing } from "@/components/landing/Landing";
import { Pricing } from "@/components/landing/Pricing";
import { StructuredData } from "@/components/landing/StructuredData";
import { Nav } from "@/components/landing/Nav";
import { SkipLink } from "@/components/ui/SkipLink";
import { Benefit, Demo, NewFeatures } from "@/components/landing/Extras";
import { Facts, Features, HowItWorks, Portuguese, Privacy } from "@/components/landing/Sections";

export const viewport: Viewport = { themeColor: "#B9D2EE" };

/** Só a home declara "/" como canônica (no layout, as outras páginas herdariam). */
export const metadata: Metadata = { alternates: { canonical: "/" } };

export default function Home() {
  return (
    <Landing>
      <StructuredData />
      <SkipLink />
      <Nav />
      <main id="conteudo" tabIndex={-1} className="focus:outline-none">
        <Hero />
        <Facts />
        <Benefit />
        <HowItWorks />
        <Demo />
        <Features />
        <NewFeatures />
        <Pricing />
        <Portuguese />
        <Privacy />
        <Faq />
        <FinalCta />
      </main>
      <Footer />
    </Landing>
  );
}
