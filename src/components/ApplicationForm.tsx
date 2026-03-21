"use client";

import React, { useState } from "react";

interface FormData {
  name: string;
  email: string;
  country: string;
  experience: string;
  goals: string;
  ageConfirmed: boolean;
}

const initial: FormData = { name: "", email: "", country: "", experience: "", goals: "", ageConfirmed: false };

export default function ApplicationForm() {
  const [form, setForm] = useState<FormData>(initial);
  const [status, setStatus] = useState<"idle" | "submitting" | "success" | "error">("idle");

  const set = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement | HTMLSelectElement>) =>
    setForm((p) => ({ ...p, [e.target.name]: e.target.value }));

  const submit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!form.ageConfirmed) return;
    setStatus("submitting");
    try {
      const r = await fetch("/api/apply", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(form) });
      if (r.ok) { setStatus("success"); setForm(initial); } else setStatus("error");
    } catch { setStatus("error"); }
  };

  const inputCls = "w-full bg-dark-800 border border-dark-400 rounded-lg px-4 py-3 text-white placeholder-gray-500 focus:outline-none focus:border-neon focus:ring-1 focus:ring-neon transition-colors";

  return (
    <section id="apply" className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
      <div className="absolute inset-0 bg-gradient-to-b from-dark-900 via-[#120810] to-dark-950" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_50%_0%,rgba(255,23,68,0.1),transparent_50%)]" />
      <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/50 to-transparent" />

      <div className="relative max-w-2xl mx-auto">
        <div className="text-center mb-10">
          <h2 className="text-3xl md:text-4xl font-black text-white mb-3">Ready to Start Earning?</h2>
          <p className="text-gray-400 text-lg">Tell us a bit about yourself and we&apos;ll reach out with next steps.</p>
        </div>

        {status === "success" ? (
          <div className="bg-neon/10 border border-neon/30 rounded-2xl p-8 text-center space-y-3 neon-box">
            <div className="text-5xl text-neon">✓</div>
            <h3 className="text-xl font-bold text-white">Application Sent!</h3>
            <p className="text-gray-300">Thanks for applying. Our team will review your info and reach out within 24–48 hours.</p>
            <button onClick={() => setStatus("idle")} className="text-neon font-bold text-sm hover:underline mt-2">Submit Another</button>
          </div>
        ) : (
          <form onSubmit={submit} className="space-y-5 bg-dark-800/40 border border-dark-400 rounded-2xl p-6 sm:p-8 neon-box">
            <div className="grid sm:grid-cols-2 gap-5">
              <div className="space-y-2">
                <label htmlFor="name" className="block text-sm font-medium text-gray-300">Name <span className="text-neon">*</span></label>
                <input id="name" name="name" required placeholder="Your full name" value={form.name} onChange={set} className={inputCls} />
              </div>
              <div className="space-y-2">
                <label htmlFor="email" className="block text-sm font-medium text-gray-300">Email <span className="text-neon">*</span></label>
                <input id="email" name="email" type="email" required placeholder="you@email.com" value={form.email} onChange={set} className={inputCls} />
              </div>
            </div>

            <div className="grid sm:grid-cols-2 gap-5">
              <div className="space-y-2">
                <label htmlFor="country" className="block text-sm font-medium text-gray-300">Country <span className="text-neon">*</span></label>
                <input id="country" name="country" required placeholder="e.g., United States" value={form.country} onChange={set} className={inputCls} />
              </div>
              <div className="space-y-2">
                <label htmlFor="experience" className="block text-sm font-medium text-gray-300">Experience</label>
                <select id="experience" name="experience" value={form.experience} onChange={set} className={inputCls}>
                  <option value="">Select experience</option>
                  <option value="new">New — never streamed</option>
                  <option value="some">Some experience</option>
                  <option value="experienced">Experienced model</option>
                </select>
              </div>
            </div>

            <div className="space-y-2">
              <label htmlFor="goals" className="block text-sm font-medium text-gray-300">Tell us about your goals</label>
              <textarea id="goals" name="goals" rows={4} placeholder="What are you hoping to achieve?" value={form.goals} onChange={set} className={inputCls + " resize-none"} />
            </div>

            <div className="flex items-start gap-3">
              <input type="checkbox" id="age" checked={form.ageConfirmed} onChange={(e) => setForm((p) => ({ ...p, ageConfirmed: e.target.checked }))} required className="mt-1 w-4 h-4 accent-neon" />
              <label htmlFor="age" className="text-sm text-gray-300">
                I confirm that I am <strong className="text-white">18 years or older</strong> and agree to be contacted by XCamModels.
              </label>
            </div>

            {status === "error" && (
              <div className="bg-red-500/10 border border-red-500/30 rounded-lg p-4 text-red-300 text-sm">Something went wrong. Please try again.</div>
            )}

            <button type="submit" disabled={status === "submitting" || !form.ageConfirmed} className="w-full bg-neon hover:bg-neon-pink disabled:opacity-50 text-white font-bold py-4 rounded-full transition-all hover:shadow-[0_0_30px_rgba(255,23,68,0.5)] neon-border text-sm tracking-wide">
              {status === "submitting" ? "Submitting..." : "APPLY TO XCAMMODELS"}
            </button>
          </form>
        )}
      </div>
    </section>
  );
}
