import Header from "@/components/layout/Header";
import Footer from "@/components/layout/Footer";
import Hero from "@/components/sections/Hero";
import Strip from "@/components/sections/Strip";
import WhyJoin from "@/components/sections/WhyJoin";
import Platforms from "@/components/sections/Platforms";
import Earnings from "@/components/sections/Earnings";
import HowItWorks from "@/components/sections/HowItWorks";
import FAQ from "@/components/sections/FAQ";
import ApplyForm from "@/components/sections/ApplyForm";

export default function Home() {
  return (
    <>
      <Header />
      <main className="flex-1">
        <Hero />
        <Strip />
        <WhyJoin />
        <Platforms />
        <Earnings />
        <HowItWorks />
        <FAQ />
        <ApplyForm />
      </main>
      <Footer />
    </>
  );
}
