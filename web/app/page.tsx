import { BeforeAfter } from "@/components/sections/BeforeAfter";
import { Faq } from "@/components/sections/Faq";
import { Features } from "@/components/sections/Features";
import { FinalCta } from "@/components/sections/FinalCta";
import { Footer } from "@/components/sections/Footer";
import { Hero } from "@/components/sections/Hero";
import { HowItWorks } from "@/components/sections/HowItWorks";
import { Navbar } from "@/components/sections/Navbar";
import { Portuguese } from "@/components/sections/Portuguese";
import { Privacy } from "@/components/sections/Privacy";
import { MotionProvider } from "@/components/ui/MotionProvider";
import { SmoothScroll } from "@/components/ui/SmoothScroll";

export default function Home() {
  return (
    <MotionProvider>
      <SmoothScroll />
      <Navbar />
      <main>
        <Hero />
        <BeforeAfter />
        <HowItWorks />
        <Features />
        <Portuguese />
        <Privacy />
        <Faq />
        <FinalCta />
      </main>
      <Footer />
    </MotionProvider>
  );
}
