import Header from "@/components/Header";
import Hero from "@/components/Hero";
import Platforms from "@/components/Platforms";
import Benefits from "@/components/Benefits";
import GetStarted from "@/components/GetStarted";
import Tools from "@/components/Tools";
import Team from "@/components/Team";
import Blog from "@/components/Blog";
import ApplicationForm from "@/components/ApplicationForm";
import Footer from "@/components/Footer";
import ChatBox from "@/components/ChatBox";

export default function Home() {
  return (
    <>
      <Header />
      <main>
        <Hero />
        <Platforms />
        <Benefits />
        <GetStarted />
        <Tools />
        <Team />
        <Blog />
        <ApplicationForm />
      </main>
      <Footer />
      <ChatBox />
    </>
  );
}
