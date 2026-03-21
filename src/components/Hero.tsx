import React from "react";
import Button from "./Button";

export default function Hero() {
  return (
    <section className="relative min-h-screen flex items-center overflow-hidden pt-20">
      {/* Background gradient */}
      <div className="absolute inset-0 bg-gradient-to-br from-dark-900 via-dark-800 to-dark-900" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_70%_40%,rgba(255,46,159,0.08),transparent_60%)]" />

      <div className="relative max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 w-full py-12 md:py-0">
        <div className="grid md:grid-cols-2 gap-8 md:gap-12 items-center">
          {/* Left — Text */}
          <div className="space-y-6 md:space-y-8">
            <span className="inline-block text-xs font-bold tracking-[0.25em] text-pink-500 uppercase">
              Professional Agency
            </span>

            <h1 className="space-y-1">
              <span className="block text-4xl sm:text-5xl lg:text-7xl font-extrabold text-white leading-[1.05]">
                Your Career.
              </span>
              <span className="block text-4xl sm:text-5xl lg:text-7xl font-extrabold text-pink-500 leading-[1.05]">
                Your Terms.
              </span>
            </h1>

            <p className="text-gray-300 text-base sm:text-lg max-w-lg leading-relaxed">
              Join XCamModels and launch your career as a professional cam model.
              Earn serious income on your own schedule, connect with a global
              audience, and join a growing network of successful women.
            </p>

            <div className="flex flex-wrap gap-4">
              <Button variant="primary" size="lg" href="#apply">
                START YOUR JOURNEY
              </Button>
              <Button variant="secondary" size="lg" href="#features">
                Learn More
                <svg className="ml-2 w-4 h-4" viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="2">
                  <path d="M4 6l4 4 4-4" />
                </svg>
              </Button>
            </div>
          </div>

          {/* Right — Studio Visual */}
          <div className="relative flex justify-center md:justify-end">
            <div className="relative w-72 h-80 sm:w-80 sm:h-96 md:w-96 md:h-[28rem]">
              {/* Ring light glow */}
              <div className="absolute top-4 right-4 w-48 h-48 sm:w-56 sm:h-56 rounded-full border-4 border-pink-500/30 shadow-[0_0_60px_rgba(255,46,159,0.15)]" />
              <div className="absolute top-6 right-6 w-44 h-44 sm:w-52 sm:h-52 rounded-full border-2 border-white/10" />

              {/* Main card / placeholder */}
              <div className="absolute inset-0 rounded-2xl bg-gradient-to-br from-dark-600 to-dark-800 border border-dark-400 overflow-hidden flex flex-col items-center justify-center">
                {/* Streaming desk illustration */}
                <div className="w-full h-full relative flex flex-col items-center justify-end pb-8">
                  {/* Silhouette area */}
                  <div className="absolute inset-0 bg-gradient-to-t from-pink-500/10 via-transparent to-transparent" />

                  {/* Desk */}
                  <div className="relative w-4/5 space-y-3">
                    {/* Monitor */}
                    <div className="w-full h-20 sm:h-24 bg-dark-500 rounded-lg border border-dark-400 flex items-center justify-center">
                      <div className="w-3 h-3 rounded-full bg-pink-500 animate-pulse" />
                    </div>
                    {/* Desk surface */}
                    <div className="w-full h-3 bg-dark-400 rounded-full" />
                    {/* Peripherals */}
                    <div className="flex justify-between px-4">
                      {/* Mic */}
                      <div className="flex flex-col items-center gap-1">
                        <div className="w-4 h-8 bg-dark-400 rounded-full" />
                        <div className="w-6 h-1 bg-dark-500 rounded" />
                      </div>
                      {/* Headphones */}
                      <div className="w-10 h-6 border-2 border-dark-400 rounded-t-full" />
                      {/* Keyboard */}
                      <div className="w-14 h-4 bg-dark-400 rounded" />
                    </div>
                  </div>
                </div>
              </div>

              {/* Floating badge */}
              <div className="absolute -bottom-3 -left-3 bg-pink-500 text-white text-xs font-bold px-4 py-2 rounded-full shadow-lg shadow-pink-500/30">
                TOP STUDIO 2025
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
