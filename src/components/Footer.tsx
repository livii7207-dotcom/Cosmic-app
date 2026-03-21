import React from "react";

export default function Footer() {
  return (
    <footer className="bg-dark-900 border-t border-dark-500/50 px-4 sm:px-6 lg:px-8 py-10">
      <div className="max-w-6xl mx-auto flex flex-col md:flex-row items-center justify-between gap-6">
        <div className="text-center md:text-left">
          <span className="text-xl font-bold text-pink-500">XCamModels</span>
          <p className="text-gray-400 text-sm mt-1">
            &copy; {new Date().getFullYear()} XCamModels. All rights reserved.
          </p>
        </div>

        <div className="flex items-center gap-6 text-sm text-gray-400">
          <a href="#" className="hover:text-white transition-colors">Terms</a>
          <a href="#" className="hover:text-white transition-colors">Privacy</a>
          <a href="#" className="hover:text-white transition-colors">Contact</a>
        </div>

        <p className="text-xs text-gray-400/60">Made with Manus</p>
      </div>
    </footer>
  );
}
