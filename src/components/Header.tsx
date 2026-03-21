"use client";

import React, { useState, useEffect } from "react";

export default function Header() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const handleScroll = () => setScrolled(window.scrollY > 20);
    window.addEventListener("scroll", handleScroll);
    return () => window.removeEventListener("scroll", handleScroll);
  }, []);

  const navLinks = [
    { label: "Home", href: "#" },
    { label: "Platforms", href: "#platforms" },
    { label: "Benefits", href: "#benefits" },
    { label: "Get Started", href: "#get-started" },
    { label: "Team", href: "#team" },
  ];

  return (
    <header className={`fixed top-0 left-0 right-0 z-50 transition-all duration-300 ${scrolled ? "bg-dark-950/95 backdrop-blur-md border-b border-neon-red/10" : "bg-transparent"}`}>
      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16 md:h-20">
          <a href="#" className="flex items-center gap-1">
            <span className="text-2xl font-bold neon-flicker">
              <span className="text-neon-red">XCam</span>
              <span className="text-white">Models</span>
            </span>
          </a>

          <nav className="hidden md:flex items-center gap-8">
            {navLinks.map((link) => (
              <a
                key={link.label}
                href={link.href}
                className="text-sm text-gray-400 hover:text-neon-red transition-colors duration-200"
              >
                {link.label}
              </a>
            ))}
          </nav>

          <a
            href="#apply"
            className="hidden md:inline-flex items-center justify-center bg-neon-red hover:bg-neon-pink text-white font-bold text-sm px-6 py-2.5 rounded-full transition-all duration-200 hover:shadow-[0_0_25px_rgba(255,23,68,0.5)] neon-border"
          >
            REGISTER
          </a>

          <button
            className="md:hidden text-white p-2"
            onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
            aria-label="Toggle menu"
          >
            <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
              {mobileMenuOpen ? (
                <path d="M6 6l12 12M6 18L18 6" />
              ) : (
                <path d="M3 6h18M3 12h18M3 18h18" />
              )}
            </svg>
          </button>
        </div>

        {mobileMenuOpen && (
          <nav className="md:hidden py-4 border-t border-neon-red/20 flex flex-col gap-3">
            {navLinks.map((link) => (
              <a
                key={link.label}
                href={link.href}
                className="text-gray-300 hover:text-neon-red py-2 transition-colors"
                onClick={() => setMobileMenuOpen(false)}
              >
                {link.label}
              </a>
            ))}
            <a
              href="#apply"
              className="inline-flex items-center justify-center bg-neon-red text-white font-bold text-sm px-6 py-2.5 rounded-full w-fit mt-2"
              onClick={() => setMobileMenuOpen(false)}
            >
              REGISTER
            </a>
          </nav>
        )}
      </div>
    </header>
  );
}
