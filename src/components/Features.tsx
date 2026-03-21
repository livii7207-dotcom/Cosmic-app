import React from "react";
import Section from "./Section";
import Card from "./Card";

const DollarIcon = () => (
  <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <line x1="12" y1="1" x2="12" y2="23" />
    <path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6" />
  </svg>
);

const ClockIcon = () => (
  <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <circle cx="12" cy="12" r="10" />
    <polyline points="12 6 12 12 16 14" />
  </svg>
);

const ShieldIcon = () => (
  <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
  </svg>
);

const HeadphonesIcon = () => (
  <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <path d="M3 18v-6a9 9 0 0 1 18 0v6" />
    <path d="M21 19a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3zM3 19a2 2 0 0 0 2 2h1a2 2 0 0 0 2-2v-3a2 2 0 0 0-2-2H3z" />
  </svg>
);

const GlobeIcon = () => (
  <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
    <circle cx="12" cy="12" r="10" />
    <line x1="2" y1="12" x2="22" y2="12" />
    <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
  </svg>
);

const features = [
  {
    icon: <DollarIcon />,
    title: "Earn Serious Income",
    description:
      "Set your own rates and earn generous payouts with professional guidance to maximize your potential.",
  },
  {
    icon: <ClockIcon />,
    title: "Work Your Schedule",
    description:
      "Stream when you want, for as long as you want — your time, your rules.",
  },
  {
    icon: <HeadphonesIcon />,
    title: "Professional Support",
    description:
      "Get dedicated account managers, tech support, and mentoring from experienced models.",
  },
  {
    icon: <ShieldIcon />,
    title: "Safe & Secure Platform",
    description:
      "Your privacy is our priority. We provide tools to protect your identity and keep you safe online.",
  },
  {
    icon: <GlobeIcon />,
    title: "Global Audience",
    description:
      "Connect with viewers worldwide across top platforms like Chaturbate, Stripchat, and more.",
  },
];

export default function Features() {
  return (
    <Section id="features" className="bg-dark-800">
      <div className="text-center mb-12 md:mb-16">
        <h2 className="text-3xl md:text-5xl font-bold text-white mb-4">
          Why Join XCamModels?
        </h2>
        <p className="text-gray-400 text-lg">
          Professional support for your streaming career
        </p>
      </div>

      <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
        {features.map((feature) => (
          <Card key={feature.title} {...feature} />
        ))}
      </div>
    </Section>
  );
}
