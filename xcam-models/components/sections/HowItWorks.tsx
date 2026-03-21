const STEPS = [
  { num: "01", title: "Apply Online", body: "Fill out our quick application form. Takes less than 2 minutes. Must be 18+." },
  { num: "02", title: "Get Verified", body: "We review your application and verify your ID. All info is strictly confidential." },
  { num: "03", title: "Studio Setup", body: "We set up accounts on all major platforms, optimise your profile, and get you camera-ready." },
  { num: "04", title: "Start Earning", body: "Go live and start earning. Your dedicated manager is on call whenever you need support." },
];

export default function HowItWorks() {
  return (
    <section id="how" className="py-28 district-bg">
      <div className="max-w-7xl mx-auto px-6 text-center">
        <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-red">Get Started</span>
        <div className="tube-h-red w-24 mx-auto mb-6" />
        <h2 className="text-5xl font-black text-white mb-4">
          How It <span className="neon-pink">Works</span>
        </h2>
        <p className="text-white/50 text-lg mb-16">Go from application to earning in as little as 48 hours</p>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-6 relative">
          {/* Connecting line */}
          <div className="absolute top-1/4 left-0 right-0 h-px hidden lg:block"
            style={{ background: "linear-gradient(90deg, transparent, rgba(255,0,128,0.3), transparent)" }} />

          {STEPS.map((s, i) => (
            <div key={s.num} className="glow-card rounded-2xl p-8 flex flex-col items-center text-center relative">
              <div className="text-5xl font-black mb-4 neon-pink" style={{ opacity: 0.35 }}>{s.num}</div>
              {i < STEPS.length - 1 && (
                <div className="absolute -right-3 top-1/2 -translate-y-1/2 text-pink-400/40 text-xl hidden lg:block z-10">→</div>
              )}
              <h3 className="text-base font-black text-white mb-3">{s.title}</h3>
              <p className="text-sm text-white/45 leading-relaxed">{s.body}</p>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
