export default function Footer() {
  return (
    <footer style={{ background: "rgba(13,0,21,0.9)", borderTop: "1px solid rgba(255,0,128,0.15)" }}>
      <div className="max-w-7xl mx-auto px-6 py-16 grid grid-cols-1 md:grid-cols-4 gap-12">
        <div className="md:col-span-2">
          <span className="text-2xl font-black tracking-tight neon-pink block mb-1">XCamModels</span>
          <span className="text-[10px] font-bold tracking-[0.18em] text-pink-400/50 uppercase block mb-4">Professional Studio</span>
          <p className="text-sm text-white/40 leading-relaxed max-w-xs">
            A professional cam model studio helping ambitious individuals build real careers across the world's top platforms.
          </p>
          <div className="flex gap-3 mt-6">
            {["Instagram","Twitter","Telegram"].map(s => (
              <a key={s} href="#"
                className="w-9 h-9 rounded-lg flex items-center justify-center text-xs font-bold
                           border border-pink-500/20 text-pink-400/50 hover:text-pink-400
                           hover:border-pink-500/50 transition-all">
                {s[0]}
              </a>
            ))}
          </div>
        </div>

        <div>
          <h4 className="text-xs font-bold uppercase tracking-widest text-white/60 mb-5">Quick Links</h4>
          <ul className="space-y-3">
            {[["#why","Why Join"],["#platforms","Platforms"],["#earnings","Earnings"],["#how","How It Works"],["#faq","FAQ"],["#apply","Apply Now"]].map(([href, label]) => (
              <li key={href}><a href={href} className="text-sm text-white/40 hover:text-pink-400 transition-colors">{label}</a></li>
            ))}
          </ul>
        </div>

        <div>
          <h4 className="text-xs font-bold uppercase tracking-widest text-white/60 mb-5">Legal</h4>
          <ul className="space-y-3">
            {["Privacy Policy","Terms of Service","Model Agreement","DMCA Policy","Contact Us"].map(l => (
              <li key={l}><a href="#" className="text-sm text-white/40 hover:text-pink-400 transition-colors">{l}</a></li>
            ))}
          </ul>
        </div>
      </div>

      <div style={{ borderTop: "1px solid rgba(255,255,255,0.04)" }}
        className="max-w-7xl mx-auto px-6 py-5 flex flex-col sm:flex-row justify-between items-center gap-3">
        <p className="text-xs text-white/25">© 2025 XCam Models Studio. All rights reserved. All models are 18+ years of age.</p>
        <span className="text-[10px] font-black tracking-widest px-3 py-1 rounded"
          style={{ background: "#ff0033", color: "#fff" }}>18+ ONLY</span>
      </div>
    </footer>
  );
}
