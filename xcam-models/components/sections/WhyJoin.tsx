const FEATURES = [
  { icon: "$", title: "Earn Serious Income", body: "Set your own rates and earn generous splits. Our models average $500–$5,000 per week. Daily pay available." },
  { icon: "⏱", title: "Work Your Schedule", body: "Stream when you want, for as long as you choose. No minimum hours. Full flexibility, always." },
  { icon: "🛡", title: "Full Privacy & Safety", body: "We protect your identity, manage DMCA takedowns, and keep your personal info 100% confidential." },
  { icon: "📡", title: "Multi-Platform Streaming", body: "We broadcast you across Chaturbate, StripChat, BongaCams, MFC and more — simultaneously — from one stream." },
  { icon: "🎧", title: "24/7 Studio Support", body: "Dedicated account manager, lighting guidance, technical setup help, and coaching available round the clock." },
  { icon: "📈", title: "Growth & Coaching", body: "We teach you how to grow your fanbase, maximise tokens, and build recurring income streams beyond live shows." },
];

export default function WhyJoin() {
  return (
    <section id="why" className="py-28" style={{ background: "rgba(13,0,21,0.5)" }}>
      <div className="max-w-7xl mx-auto px-6">
        <div className="text-center mb-16">
          <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-pink">Why XCam Models Studio</span>
          <div className="tube-h-pink w-24 mx-auto mb-6" />
          <h2 className="text-5xl font-black text-white mb-4">
            Why Join <span className="neon-pink">XCamModels?</span>
          </h2>
          <p className="text-white/50 text-lg">Professional support for your streaming career</p>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {FEATURES.map((f) => (
            <div key={f.title} className="glow-card rounded-2xl p-8">
              <div className="text-3xl mb-5">{f.icon}</div>
              <h3 className="text-lg font-black text-white mb-3">{f.title}</h3>
              <p className="text-sm text-white/50 leading-relaxed">{f.body}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
