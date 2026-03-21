"use client";
import { useState, FormEvent } from "react";

const PLATFORMS = ["Chaturbate","StripChat","BongaCams","MyFreeCams","Streamate","All Platforms"];
const EXPERIENCE = ["No experience – I'm new","Some experience (< 6 months)","Experienced (6+ months)","Very experienced (2+ years)"];

export default function ApplyForm() {
  const [selected, setSelected] = useState<string[]>(["All Platforms"]);
  const [success, setSuccess] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const togglePlatform = (p: string) => {
    setSelected(prev => prev.includes(p) ? prev.filter(x => x !== p) : [...prev, p]);
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    // Simulate API call — wire up to real endpoint as needed
    await new Promise(r => setTimeout(r, 1200));
    setLoading(false);
    setSuccess(true);
  };

  return (
    <section id="apply" className="py-28 district-bg">
      <div className="max-w-7xl mx-auto px-6">
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-16 items-start">

          {/* Left copy */}
          <div className="pt-4">
            <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-red">Join The Studio</span>
            <div className="tube-h-red w-24 mb-6" />
            <h2 className="text-5xl font-black text-white mb-5">
              Start Your Journey <span className="neon-pink">Today</span>
            </h2>
            <p className="text-white/50 leading-relaxed mb-8">
              Applications are free and take less than 2 minutes. Our team will reach out within 24 hours to get you started.
            </p>

            <ul className="space-y-4 mb-10">
              {[
                "Free to join — no hidden fees",
                "18+ only – ID required",
                "All genders welcome",
                "Work from anywhere",
                "Full studio support from day one",
              ].map(item => (
                <li key={item} className="flex items-center gap-3 text-sm font-semibold text-white/70">
                  <span className="w-5 h-5 rounded-full flex items-center justify-center text-xs flex-shrink-0"
                    style={{ background: "rgba(255,0,128,0.15)", color: "#ff0080", border: "1px solid rgba(255,0,128,0.3)" }}>✓</span>
                  {item}
                </li>
              ))}
            </ul>

            <div className="glow-card rounded-2xl p-6">
              <p className="text-xs font-bold uppercase tracking-widest text-pink-400/60 mb-2">Response time</p>
              <p className="text-2xl font-black text-white">Within 24 Hours</p>
              <p className="text-sm text-white/40 mt-1">of receiving your application</p>
            </div>
          </div>

          {/* Form */}
          <div className="rounded-2xl p-8"
            style={{ background: "rgba(13,0,21,0.8)", border: "1px solid rgba(255,0,128,0.25)", boxShadow: "0 0 40px rgba(255,0,128,0.08)" }}>
            <h3 className="text-2xl font-black text-white mb-8">Apply Now</h3>

            {success ? (
              <div className="text-center py-12">
                <div className="text-5xl mb-5">✅</div>
                <h4 className="text-xl font-black text-white mb-3">Application Received!</h4>
                <p className="text-white/50">We'll contact you within 24 hours. Check your email and WhatsApp.</p>
              </div>
            ) : (
              <form onSubmit={handleSubmit} className="space-y-5">
                <div className="grid grid-cols-2 gap-4">
                  <div>
                    <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">First Name *</label>
                    <input required placeholder="Your first name"
                      className="neon-input w-full rounded-lg px-4 py-3 text-sm" />
                  </div>
                  <div>
                    <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">Age *</label>
                    <input required type="number" min={18} placeholder="18+" 
                      className="neon-input w-full rounded-lg px-4 py-3 text-sm" />
                  </div>
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">Email Address *</label>
                  <input required type="email" placeholder="your@email.com"
                    className="neon-input w-full rounded-lg px-4 py-3 text-sm" />
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">WhatsApp / Telegram</label>
                  <input placeholder="+1 234 567 8900"
                    className="neon-input w-full rounded-lg px-4 py-3 text-sm" />
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">Country *</label>
                  <select required className="neon-input w-full rounded-lg px-4 py-3 text-sm">
                    <option value="">Select your country</option>
                    {["United States","United Kingdom","Canada","Australia","Romania","Colombia","Mexico","Philippines","Other"].map(c => (
                      <option key={c}>{c}</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">Experience Level</label>
                  <select className="neon-input w-full rounded-lg px-4 py-3 text-sm">
                    {EXPERIENCE.map(e => <option key={e}>{e}</option>)}
                  </select>
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-3">Platforms of Interest</label>
                  <div className="grid grid-cols-2 gap-2">
                    {PLATFORMS.map(p => (
                      <label key={p} className="flex items-center gap-2.5 cursor-pointer group">
                        <input type="checkbox" checked={selected.includes(p)}
                          onChange={() => togglePlatform(p)}
                          className="accent-pink-500 w-4 h-4" />
                        <span className="text-sm text-white/50 group-hover:text-white/80 transition-colors">{p}</span>
                      </label>
                    ))}
                  </div>
                </div>

                <div>
                  <label className="block text-[10px] font-bold uppercase tracking-widest text-white/40 mb-2">Anything else?</label>
                  <textarea rows={3} placeholder="Questions, goals, or anything you'd like to share..."
                    className="neon-input w-full rounded-lg px-4 py-3 text-sm resize-none" />
                </div>

                <div className="flex items-start gap-3">
                  <input required type="checkbox" id="age18" className="accent-pink-500 mt-0.5 flex-shrink-0" />
                  <label htmlFor="age18" className="text-xs text-white/35 leading-relaxed cursor-pointer">
                    I confirm I am 18+ years of age and agree to the{" "}
                    <a href="#" className="text-pink-400 underline">Terms</a> and{" "}
                    <a href="#" className="text-pink-400 underline">Privacy Policy</a>.
                    All information is kept strictly confidential.
                  </label>
                </div>

                {error && <p className="text-red-400 text-sm">{error}</p>}

                <button type="submit" disabled={loading}
                  className="btn-neon w-full py-4 rounded-lg text-sm disabled:opacity-50 disabled:cursor-not-allowed">
                  {loading ? "SUBMITTING..." : "SUBMIT APPLICATION"}
                </button>
              </form>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
