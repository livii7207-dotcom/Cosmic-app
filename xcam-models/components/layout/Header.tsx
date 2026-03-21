"use client";
import { useState } from "react";
import Link from "next/link";

export default function Header() {
  const [open, setOpen] = useState(false);

  return (
    <header className="fixed top-0 left-0 right-0 z-50"
      style={{ background: "rgba(7,7,15,0.92)", backdropFilter: "blur(16px)", borderBottom: "1px solid rgba(255,0,128,0.15)" }}>
      <div className="max-w-7xl mx-auto px-6 py-4 flex items-center justify-between">
        {/* Logo */}
        <Link href="/" className="flex flex-col leading-none">
          <span className="text-2xl font-black tracking-tight neon-pink">XCamModels</span>
          <span className="text-[10px] font-bold tracking-[0.18em] text-pink-400/60 uppercase">Professional Studio</span>
        </Link>

        {/* Desktop nav */}
        <nav className="hidden md:flex items-center gap-8">
          {[["#why","Why Join"],["#platforms","Platforms"],["#earnings","Earnings"],["#how","How It Works"],["#faq","FAQ"]].map(([href, label]) => (
            <a key={href} href={href}
              className="text-sm font-semibold text-white/50 hover:text-white transition-colors tracking-wide">
              {label}
            </a>
          ))}
        </nav>

        <a href="#apply"
          className="hidden md:inline-flex items-center btn-neon px-5 py-2.5 rounded-md text-sm">
          JOIN NOW
        </a>

        {/* Hamburger */}
        <button className="md:hidden text-pink-400 text-2xl" onClick={() => setOpen(!open)}>
          {open ? "✕" : "☰"}
        </button>
      </div>

      {/* Mobile menu */}
      {open && (
        <div className="md:hidden px-6 pb-6 flex flex-col gap-4"
          style={{ background: "rgba(13,0,21,0.98)", borderTop: "1px solid rgba(255,0,128,0.15)" }}>
          {[["#why","Why Join"],["#platforms","Platforms"],["#earnings","Earnings"],["#how","How It Works"],["#faq","FAQ"]].map(([href, label]) => (
            <a key={href} href={href} onClick={() => setOpen(false)}
              className="text-base font-semibold text-white/70 hover:text-pink-400 transition-colors py-2
                         border-b border-white/5">
              {label}
            </a>
          ))}
          <a href="#apply" onClick={() => setOpen(false)}
            className="btn-neon text-center px-5 py-3 rounded-md text-sm mt-2">
            JOIN NOW
          </a>
        </div>
      )}
    </header>
  );
}
