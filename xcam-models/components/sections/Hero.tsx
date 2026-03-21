import Image from "next/image";

const MODELS = [
  { src: "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=600&q=85", alt: "Model 1" },
  { src: "https://images.unsplash.com/photo-1524504388940-b1c1722653e1?w=600&q=85", alt: "Model 2" },
  { src: "https://images.unsplash.com/photo-1531746020798-e6953c6e8e04?w=600&q=85", alt: "Model 3" },
];

export default function Hero() {
  return (
    <section id="home" className="relative min-h-screen flex items-center district-bg scanlines overflow-hidden pt-24">

      {/* Neon tube top */}
      <div className="absolute top-0 left-0 right-0 tube-h-red" />

      {/* Background glow orbs */}
      <div className="absolute top-1/4 left-1/4 w-96 h-96 rounded-full pointer-events-none"
        style={{ background: "radial-gradient(circle, rgba(255,0,51,0.12) 0%, transparent 70%)" }} />
      <div className="absolute bottom-1/4 right-1/4 w-96 h-96 rounded-full pointer-events-none"
        style={{ background: "radial-gradient(circle, rgba(255,0,128,0.1) 0%, transparent 70%)" }} />

      <div className="max-w-7xl mx-auto px-6 py-20 grid grid-cols-1 lg:grid-cols-2 gap-16 items-center w-full relative z-10">

        {/* LEFT: Copy */}
        <div>
          <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-6 px-3 py-1.5 rounded"
            style={{ color: "#ff0080", border: "1px solid rgba(255,0,128,0.35)", background: "rgba(255,0,128,0.08)" }}>
            Professional Cam Model Studio
          </span>

          <h1 className="text-6xl sm:text-7xl font-black leading-[0.95] tracking-tight text-white mb-4">
            Your Career.
          </h1>
          <h1 className="text-6xl sm:text-7xl font-black leading-[0.95] tracking-tight neon-pink mb-8">
            Your Terms.
          </h1>

          <p className="text-lg text-white/60 leading-relaxed max-w-lg mb-10">
            Join XCamModels Studio and launch your career across the world's top cam platforms.
            Earn serious income on your schedule — with full studio support behind you every step of the way.
          </p>

          <div className="flex flex-wrap gap-4">
            <a href="#apply"
              className="btn-neon px-8 py-4 rounded-lg text-sm inline-flex items-center gap-2">
              START YOUR JOURNEY
            </a>
            <a href="#why"
              className="btn-ghost px-8 py-4 rounded-lg text-sm inline-flex items-center gap-2">
              Learn More ↓
            </a>
          </div>

          {/* Stats strip */}
          <div className="flex gap-8 mt-14 pt-8"
            style={{ borderTop: "1px solid rgba(255,0,128,0.15)" }}>
            {[["$0","Startup Cost"],["6+","Platforms"],["Daily","Pay Available"],["24/7","Support"]].map(([val, label]) => (
              <div key={label}>
                <div className="text-xl font-black neon-pink">{val}</div>
                <div className="text-xs text-white/40 font-semibold uppercase tracking-wider mt-0.5">{label}</div>
              </div>
            ))}
          </div>
        </div>

        {/* RIGHT: Model photos */}
        <div className="relative hidden lg:block">
          {/* Tube decorations */}
          <div className="absolute -left-8 top-10 bottom-10 tube-v-pink" />

          <div className="grid grid-cols-2 gap-4">
            {/* Large photo */}
            <div className="col-span-2 relative rounded-2xl overflow-hidden img-neon-overlay"
              style={{ height: "320px", border: "1px solid rgba(255,0,128,0.3)", boxShadow: "0 0 40px rgba(255,0,128,0.15)" }}>
              <Image src={MODELS[0].src} alt={MODELS[0].alt} fill className="object-cover object-top" unoptimized />
              <div className="absolute inset-0 scanlines" />
              {/* Neon badge */}
              <div className="absolute top-4 right-4 px-3 py-1.5 rounded text-xs font-black tracking-wide"
                style={{ background: "#ff0080", color: "#fff", boxShadow: "0 0 12px rgba(255,0,128,0.6)" }}>
                ★ TOP STUDIO
              </div>
            </div>

            {/* Two smaller photos */}
            {MODELS.slice(1).map((m, i) => (
              <div key={i} className="relative rounded-xl overflow-hidden img-neon-overlay"
                style={{ height: "200px", border: "1px solid rgba(255,0,128,0.2)", boxShadow: "0 0 20px rgba(255,0,128,0.1)" }}>
                <Image src={m.src} alt={m.alt} fill className="object-cover object-top" unoptimized />
                <div className="absolute inset-0 scanlines" />
              </div>
            ))}
          </div>

          {/* Floating earnings card */}
          <div className="absolute -bottom-4 -left-4 px-5 py-4 rounded-xl"
            style={{ background: "rgba(7,7,15,0.95)", border: "1px solid rgba(255,0,128,0.3)", backdropFilter: "blur(12px)" }}>
            <div className="text-xl font-black neon-pink">$500–$5,000</div>
            <div className="text-xs text-white/40 font-semibold tracking-wide">avg. weekly earnings</div>
          </div>
        </div>
      </div>

      {/* Neon tube bottom */}
      <div className="absolute bottom-0 left-0 right-0 tube-h-pink" />
    </section>
  );
}
