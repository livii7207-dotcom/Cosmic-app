"use client";
import { useState } from "react";

const FAQS = [
  { q: "Do I need experience?", a: "No experience needed. We train you from scratch — camera setup, lighting, platform navigation, and engagement strategies. Many of our top earners started with zero experience." },
  { q: "Is my identity kept private?", a: "Absolutely. We never share your personal details. You choose your stage name and what you show on camera. We actively monitor and issue DMCA takedowns if your content appears elsewhere without consent." },
  { q: "Which platforms will I be on?", a: "We set you up on Chaturbate, StripChat, BongaCams, MyFreeCams, Streamate, and xModels/Xcams as standard. Additional platforms like LiveJasmin, Cam4, and ImLive can be added based on your preference." },
  { q: "How and when do I get paid?", a: "We offer daily, weekly, or bi-weekly payouts. Payment methods include bank transfer, Paxum, Payoneer, and cryptocurrency. You'll have access to a live dashboard showing all your earnings across every platform." },
  { q: "What equipment do I need?", a: "A smartphone or laptop with a decent camera is enough to start. We guide you on affordable lighting and audio setups that dramatically improve your earnings. No expensive gear required." },
  { q: "Is there a contract or minimum hours?", a: "No minimum hours, no long-term contracts. You stream whenever you want. We simply ask that you notify your manager if you plan to take an extended break so we can manage your platform presence accordingly." },
];

export default function FAQ() {
  const [open, setOpen] = useState<number | null>(null);

  return (
    <section id="faq" className="py-28" style={{ background: "rgba(13,0,21,0.5)" }}>
      <div className="max-w-3xl mx-auto px-6">
        <div className="text-center mb-14">
          <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-pink">Common Questions</span>
          <div className="tube-h-pink w-24 mx-auto mb-6" />
          <h2 className="text-5xl font-black text-white">FAQ</h2>
        </div>

        <div className="space-y-3">
          {FAQS.map((f, i) => (
            <div key={i} className="rounded-xl overflow-hidden"
              style={{ background: "rgba(255,0,128,0.04)", border: `1px solid ${open === i ? "rgba(255,0,128,0.5)" : "rgba(255,0,128,0.15)"}`,
                boxShadow: open === i ? "0 0 20px rgba(255,0,128,0.1)" : "none", transition: "all 0.3s" }}>
              <button
                onClick={() => setOpen(open === i ? null : i)}
                className="w-full flex items-center justify-between text-left px-6 py-5 gap-4">
                <span className="font-bold text-white text-sm">{f.q}</span>
                <span className="text-pink-400 text-xl flex-shrink-0 transition-transform duration-300"
                  style={{ transform: open === i ? "rotate(45deg)" : "rotate(0deg)" }}>+</span>
              </button>
              {open === i && (
                <div className="px-6 pb-5">
                  <p className="text-sm text-white/50 leading-relaxed">{f.a}</p>
                </div>
              )}
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
