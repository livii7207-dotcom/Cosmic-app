import Image from "next/image";

const EARNINGS = [
  { tier: "Beginner", range: "$200–$800/wk", color: "#ff0033" },
  { tier: "Established", range: "$1,500–$5,000/wk", color: "#ff0080" },
  { tier: "Top Performer", range: "$10,000+/wk", color: "#ff2ea0" },
];

export default function Earnings() {
  return (
    <section id="earnings" className="py-28" style={{ background: "rgba(13,0,21,0.6)" }}>
      <div className="max-w-7xl mx-auto px-6">
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-20 items-center">

          {/* Left */}
          <div>
            <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-pink">Income Potential</span>
            <div className="tube-h-pink w-24 mb-6" />
            <h2 className="text-5xl font-black text-white mb-6">
              What Can You <span className="neon-pink">Earn?</span>
            </h2>
            <p className="text-white/50 leading-relaxed mb-8">
              Our studio takes the minimum so you keep the maximum. We help you work smarter across multiple platforms at once — so your income doesn't depend on a single site.
            </p>

            {/* Tier bars */}
            <div className="space-y-5 mb-10">
              {EARNINGS.map((e) => (
                <div key={e.tier} className="glow-card rounded-xl p-5 flex items-center justify-between gap-4">
                  <span className="text-sm font-bold text-white/60 uppercase tracking-wide">{e.tier}</span>
                  <span className="text-lg font-black" style={{ color: e.color, textShadow: `0 0 12px ${e.color}88` }}>
                    {e.range}
                  </span>
                </div>
              ))}
            </div>

            <ul className="space-y-3 mb-10">
              {[
                "Daily, weekly or bi-weekly payouts",
                "Bank transfer, crypto, Paxum, Payoneer",
                "Live earnings dashboard — see every token",
                "Transparent split — no hidden deductions",
              ].map(item => (
                <li key={item} className="flex items-center gap-3 text-sm text-white/60">
                  <span className="text-pink-400 flex-shrink-0">✓</span> {item}
                </li>
              ))}
            </ul>

            <a href="#apply" className="btn-neon px-8 py-4 rounded-lg text-sm inline-flex">
              Apply Now – It's Free
            </a>
          </div>

          {/* Right: stacked model photos */}
          <div className="relative hidden lg:block">
            <div className="grid grid-cols-2 gap-4">
              <div className="relative rounded-2xl overflow-hidden img-neon-overlay"
                style={{ height: "380px", border: "1px solid rgba(255,0,128,0.3)" }}>
                <Image
                  src="https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=500&q=85"
                  alt="Model earning" fill className="object-cover object-top" unoptimized />
                <div className="absolute inset-0 scanlines" />
              </div>
              <div className="flex flex-col gap-4">
                <div className="relative rounded-2xl overflow-hidden img-neon-overlay flex-1"
                  style={{ border: "1px solid rgba(255,0,51,0.3)" }}>
                  <Image
                    src="https://images.unsplash.com/photo-1487412720507-e7ab37603c6f?w=500&q=85"
                    alt="Model 2" fill className="object-cover object-top" unoptimized />
                  <div className="absolute inset-0 scanlines" />
                </div>
                <div className="relative rounded-2xl overflow-hidden img-neon-overlay flex-1"
                  style={{ border: "1px solid rgba(255,0,128,0.3)" }}>
                  <Image
                    src="https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=500&q=85"
                    alt="Model 3" fill className="object-cover object-top" unoptimized />
                  <div className="absolute inset-0 scanlines" />
                </div>
              </div>
            </div>

            {/* Neon tube decoration */}
            <div className="absolute -right-6 top-20 bottom-20 tube-v-pink" />
          </div>
        </div>
      </div>
    </section>
  );
}
