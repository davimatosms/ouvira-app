import type { Viewport } from "next";
import { Faq } from "@/components/landing/Faq";
import { FinalCta } from "@/components/landing/FinalCta";
import { Footer } from "@/components/landing/Footer";
import { Hero } from "@/components/landing/Hero";
import { Landing } from "@/components/landing/Landing";
import { Pricing } from "@/components/landing/Pricing";
import { Nav } from "@/components/landing/Nav";
import { Benefit, Demo, NewFeatures } from "@/components/landing/Extras";
import { Facts, Features, HowItWorks, Portuguese, Privacy } from "@/components/landing/Sections";

export const viewport: Viewport = { themeColor: "#B9D2EE" };

export default function Home() {
  return (
    <Landing>
      <Nav />
      <main>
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
