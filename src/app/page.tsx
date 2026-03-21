import Header from "@/components/Header";
import Hero from "@/components/Hero";
import CareerStrip from "@/components/CareerStrip";
import Features from "@/components/Features";
import ApplicationForm from "@/components/ApplicationForm";
import Footer from "@/components/Footer";

export default function Home() {
  return (
    <>
      <Header />
      <main>
        <Hero />
        <CareerStrip />
        <Features />
        <ApplicationForm />
      </main>
      <Footer />
    </>
  );
}
