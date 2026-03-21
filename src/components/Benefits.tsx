import React from "react";

const benefits = [
  {
    icon: (
      <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/>
      </svg>
    ),
    title: "Daily Pay Every Day",
    description:
      "Earnings are paid daily — via our convenient payment platform. We are discrete — your privacy is our highest concern. We don't pay us anything, we pay you.",
  },
  {
    icon: (
      <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
      </svg>
    ),
    title: "Support You Can Count On",
    description:
      "Our concern is that you make money, are treated fairly, and your concerns and questions are addressed with the absolute highest level of integrity and client satisfaction.",
  },
  {
    icon: (
      <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/>
      </svg>
    ),
    title: "Advances Program & Income Verification",
    description:
      "For emergency financial support tailored to qualified models. Gain peace of mind with rapid advances during unexpected circumstances, ensuring stability and security in your career.",
  },
];

export default function Benefits() {
  return (
    <section id="benefits" className="relative overflow-hidden">
      {/* Gradient background */}
      <div className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24">
        <div className="absolute inset-0 bg-gradient-to-b from-dark-700 via-[#1a0a12] to-dark-900" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_50%_0%,rgba(255,23,68,0.1),transparent_60%)]" />

        {/* Neon tube line */}
        <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/50 to-transparent" />

        <div className="relative max-w-6xl mx-auto">
          <div className="text-center mb-12">
            <p className="text-neon font-bold text-sm tracking-widest uppercase mb-3 neon-text">
              We Can Solve Your Money Problems
            </p>
            <h2 className="text-3xl md:text-5xl font-black text-white">
              What Can We Do For You?
            </h2>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {benefits.map((b) => (
              <div
                key={b.title}
                className="bg-dark-800/80 border border-dark-400 rounded-2xl p-8 text-center hover:border-neon/40 transition-all duration-300 hover:shadow-[0_0_30px_rgba(255,23,68,0.1)] group"
              >
                <div className="w-16 h-16 rounded-full bg-neon/10 border border-neon/20 flex items-center justify-center mx-auto mb-5 group-hover:bg-neon/20 transition-colors">
                  {b.icon}
                </div>
                <h3 className="text-lg font-bold text-white mb-3">{b.title}</h3>
                <p className="text-gray-400 text-sm leading-relaxed">{b.description}</p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
