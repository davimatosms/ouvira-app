import type { Viewport } from "next";
import { Faq } from "@/components/landing/Faq";
import { FinalCta } from "@/components/landing/FinalCta";
import { Footer } from "@/components/landing/Footer";
import { Hero } from "@/components/landing/Hero";
import { Landing } from "@/components/landing/Landing";
import { Nav } from "@/components/landing/Nav";
import { Facts, Features, HowItWorks, Portuguese, Privacy } from "@/components/landing/Sections";

export const viewport: Viewport = { themeColor: "#B9D2EE" };

export default function Home() {
  return (
    <Landing>
      <Nav />
      <main>
        <Hero />
        <Facts />
        <HowItWorks />
        <Features />
        <Portuguese />
        <Privacy />
        <Faq />
        <FinalCta />
      </main>
      <Footer />
    </Landing>
  );
}
