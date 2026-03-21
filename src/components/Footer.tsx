import React from "react";

export default function Footer() {
  return (
    <footer className="relative bg-dark-950 border-t border-neon/10">
      {/* Neon tube top line */}
      <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/40 to-transparent" />

      <div className="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-12">
        {/* Logo */}
        <div className="text-center mb-8">
          <span className="text-3xl font-bold">
            <span className="text-neon neon-text">XCam</span>
            <span className="text-white">Models</span>
          </span>
        </div>

        {/* Legal links */}
        <div className="flex flex-wrap items-center justify-center gap-6 text-sm text-gray-400 mb-8">
          <a href="#" className="hover:text-neon transition-colors">18 USC 2257</a>
          <a href="#" className="hover:text-neon transition-colors">Privacy Policy</a>
          <a href="#" className="hover:text-neon transition-colors">Terms of Service</a>
          <a href="#" className="hover:text-neon transition-colors">Anti-Trafficking Policy</a>
          <a href="#" className="hover:text-neon transition-colors">Contact</a>
        </div>

        {/* Copyright */}
        <div className="text-center text-xs text-gray-500 leading-relaxed max-w-3xl mx-auto">
          <p>&copy; {new Date().getFullYear()} XCamModels. All Rights Reserved.</p>
          <p className="mt-2">
            All content, images, and materials on this website are copyright protected. United States Copyright Laws and International Treaty Provisions apply.
          </p>
        </div>
      </div>
    </footer>
  );
}
