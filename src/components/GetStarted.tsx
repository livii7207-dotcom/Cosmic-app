"use client";

import React, { useState } from "react";

const steps = [
  {
    title: "1) REGISTER",
    content: "Create your free account on XCamModels. It takes less than 2 minutes — just your basic info and you're in. No fees, no commitments.",
  },
  {
    title: "2) FILL OUT YOUR PROFILE",
    content: "Complete your model profile with your preferences, experience level, and payout details. This helps us match you with the best platforms for your goals.",
  },
  {
    title: "3) CHOOSE A WEBSITE",
    content: "Pick the cam site or content platform that fits you best — Chaturbate, Stripchat, CAM4, OnlyFans, Fansly, and more. You can work on multiple platforms at once.",
  },
  {
    title: "4) GET DAILY PAY",
    content: "Start streaming or posting content and watch your earnings come in daily. Our payment system processes automatically — no waiting for weekly or monthly payouts.",
  },
];

export default function GetStarted() {
  const [openIndex, setOpenIndex] = useState<number | null>(null);

  return (
    <section id="get-started" className="relative overflow-hidden">
      <div className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24">
        <div className="absolute inset-0 bg-gradient-to-br from-[#150810] via-[#1a0a18] to-dark-900" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_60%_40%,rgba(255,23,68,0.08),transparent_60%)]" />

        <div className="relative max-w-6xl mx-auto">
          <div className="grid md:grid-cols-2 gap-12 items-center">
            {/* Left text */}
            <div>
              <p className="text-neon font-bold text-sm tracking-widest uppercase mb-3 neon-text">
                4 Easy Steps to Start Your Daily Pay
              </p>
              <h2 className="text-3xl md:text-5xl font-black text-white leading-tight">
                How to get started?
              </h2>

              {/* Illustration placeholder — streaming setup */}
              <div className="mt-8 relative rounded-2xl overflow-hidden border border-neon/20 neon-box">
                <img
                  src="https://images.unsplash.com/photo-1611162617213-7d7a39e9b1d7?w=600&h=400&fit=crop"
                  alt="Streaming setup with ring light and camera"
                  className="w-full h-64 object-cover opacity-80"
                />
                <div className="absolute inset-0 bg-gradient-to-t from-dark-950 via-dark-950/50 to-transparent" />
                <div className="absolute inset-0 bg-neon/5" />
              </div>
            </div>

            {/* Right — Accordion */}
            <div className="space-y-0">
              <div className="bg-dark-800/60 border border-dark-400 rounded-2xl overflow-hidden">
                {steps.map((step, i) => (
                  <div key={i} className="border-b border-dark-400 last:border-b-0">
                    <button
                      onClick={() => setOpenIndex(openIndex === i ? null : i)}
                      className="w-full flex items-center justify-between px-6 py-5 text-left hover:bg-dark-700/50 transition-colors"
                    >
                      <span className="font-bold text-white">{step.title}</span>
                      <svg
                        width="20"
                        height="20"
                        viewBox="0 0 24 24"
                        fill="none"
                        stroke="currentColor"
                        strokeWidth="2"
                        className={`text-neon transition-transform duration-200 ${openIndex === i ? "rotate-180" : ""}`}
                      >
                        <path d="M6 9l6 6 6-6" />
                      </svg>
                    </button>
                    {openIndex === i && (
                      <div className="px-6 pb-5">
                        <p className="text-gray-400 text-sm leading-relaxed">{step.content}</p>
                      </div>
                    )}
                  </div>
                ))}
              </div>

              <div className="pt-6 text-center">
                <a href="#apply" className="inline-flex items-center gap-2 bg-neon hover:bg-neon-pink text-white font-bold px-8 py-3.5 rounded-full transition-all hover:shadow-[0_0_30px_rgba(255,23,68,0.5)] neon-border text-sm">
                  REGISTER NOW
                  <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><circle cx="12" cy="12" r="10"/><path d="M8 12l4 4 4-4M12 8v8"/></svg>
                </a>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
