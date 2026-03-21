import React from "react";

export default function Hero() {
  return (
    <section className="relative min-h-screen flex items-center pt-20 overflow-hidden">
      {/* Background */}
      <div className="absolute inset-0 bg-dark-950" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_60%_30%,rgba(255,23,68,0.12),transparent_60%)]" />
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_20%_80%,rgba(255,23,68,0.06),transparent_50%)]" />

      {/* Red light tube bars */}
      <div className="absolute top-0 left-0 w-1 h-full bg-gradient-to-b from-transparent via-neon/30 to-transparent" />
      <div className="absolute top-0 right-0 w-1 h-full bg-gradient-to-b from-transparent via-neon/20 to-transparent" />

      <div className="relative max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 w-full py-12 md:py-0">
        <div className="grid md:grid-cols-2 gap-10 md:gap-16 items-center">
          {/* Left — Text */}
          <div className="space-y-6">
            <p className="text-sm font-bold tracking-[0.2em] text-neon uppercase neon-text">
              Daily Payouts &middot; Real Support &middot; Work on Top Cam Sites
            </p>

            <h1 className="text-4xl sm:text-5xl lg:text-6xl font-black text-white leading-[1.1]">
              The Safest Way to{" "}
              <span className="text-neon neon-text">Earn Daily</span> as a Webcam Model
            </h1>

            {/* Feature bullets */}
            <div className="space-y-5 pt-2">
              <div className="flex items-start gap-4">
                <div className="w-12 h-12 rounded-full bg-neon/10 border border-neon/30 flex items-center justify-center shrink-0 neon-border">
                  <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
                    <line x1="12" y1="1" x2="12" y2="23"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6"/>
                  </svg>
                </div>
                <div>
                  <h3 className="font-bold text-white text-lg">Flexible daily pay job from home</h3>
                  <p className="text-gray-400 text-sm leading-relaxed mt-1">
                    XCamModels provides daily pay jobs to video chat hosts, webcam models, and content producers working from home. All you need is a webcam and be 18 years of age or over to get started — all body types welcome.
                  </p>
                </div>
              </div>

              <div className="flex items-start gap-4">
                <div className="w-12 h-12 rounded-full bg-neon/10 border border-neon/30 flex items-center justify-center shrink-0 neon-border">
                  <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
                    <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/>
                  </svg>
                </div>
                <div>
                  <h3 className="font-bold text-white text-lg">Supporting the webcam industry since 2020</h3>
                  <p className="text-gray-400 text-sm leading-relaxed mt-1">
                    Years of supporting webcam models with <strong className="text-neon">real human support, transparent payouts, and long-term stability.</strong>
                  </p>
                </div>
              </div>
            </div>

            <a href="#apply" className="inline-flex items-center bg-neon hover:bg-neon-pink text-white font-bold px-8 py-3.5 rounded-full transition-all hover:shadow-[0_0_30px_rgba(255,23,68,0.5)] neon-border text-sm tracking-wide">
              REGISTER NOW
            </a>
          </div>

          {/* Right — Model Photos */}
          <div className="relative flex justify-center md:justify-end">
            <div className="relative w-full max-w-md">
              {/* Neon glow circle behind */}
              <div className="absolute -top-8 -right-8 w-72 h-72 rounded-full bg-neon/5 blur-3xl" />

              {/* Main image */}
              <div className="relative rounded-2xl overflow-hidden border border-neon/20 neon-box">
                <img
                  src="https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=600&h=700&fit=crop&crop=face"
                  alt="Professional cam model at streaming setup"
                  className="w-full h-[400px] sm:h-[480px] object-cover"
                />
                <div className="absolute inset-0 bg-gradient-to-t from-dark-950 via-transparent to-transparent" />
                <div className="absolute inset-0 bg-gradient-to-r from-neon/5 to-transparent" />
              </div>

              {/* Floating circular photo */}
              <div className="absolute -bottom-6 -left-6 w-28 h-28 rounded-full overflow-hidden border-4 border-dark-950 neon-border animate-pulse-glow">
                <img
                  src="https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=200&h=200&fit=crop&crop=face"
                  alt="Model"
                  className="w-full h-full object-cover"
                />
              </div>

              {/* Second circular photo */}
              <div className="absolute -top-4 -left-4 w-20 h-20 rounded-full overflow-hidden border-4 border-dark-950 neon-border">
                <img
                  src="https://images.unsplash.com/photo-1517841905240-472988babdf9?w=200&h=200&fit=crop&crop=face"
                  alt="Model"
                  className="w-full h-full object-cover"
                />
              </div>

              {/* Live badge */}
              <div className="absolute top-4 right-4 bg-neon text-white text-xs font-bold px-3 py-1.5 rounded-full flex items-center gap-1.5 animate-pulse-glow">
                <span className="w-2 h-2 bg-white rounded-full animate-pulse" />
                LIVE
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
