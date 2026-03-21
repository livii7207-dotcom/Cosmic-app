import React from "react";

const tools = [
  {
    icon: (
      <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/>
      </svg>
    ),
    title: "A Computer or Mobile Phone",
    description:
      "You can start streaming with almost any modern computer running Windows or Mac OS or a smartphone! For the best video experience, we recommend a computer or phone running an i7 processor (or equivalent) and at least 3 GB of RAM.",
  },
  {
    icon: (
      <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <path d="M23 7l-7 5 7 5V7z"/><rect x="1" y="5" width="15" height="14" rx="2"/>
      </svg>
    ),
    title: "A Webcam",
    description:
      "Any webcam will work, including a built-in laptop or mobile phone camera. To help you earn more attention, we recommend a widescreen webcam with HD quality video. You can also go all out and use a camcorder and capture card for crystal clear video.",
  },
  {
    icon: (
      <svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon">
        <path d="M5 12.55a11 11 0 0 1 14.08 0"/><path d="M1.42 9a16 16 0 0 1 21.16 0"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><circle cx="12" cy="20" r="1"/>
      </svg>
    ),
    title: "Stable Internet Connection",
    description:
      "Any internet connection will get you started, but faster connections will ensure a better experience and higher quality video. Contact us if you have any questions about internet connections or speed.",
  },
];

export default function Tools() {
  return (
    <section className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
      <div className="absolute inset-0 bg-dark-900" />
      <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/30 to-transparent" />

      <div className="relative max-w-4xl mx-auto">
        <div className="mb-12">
          <p className="text-neon font-bold text-sm tracking-widest uppercase mb-2 neon-text">
            3 Tools You Need to Start Working
          </p>
          <h2 className="text-3xl md:text-4xl font-black text-white">
            What Do You Need To Start Working As A Cammodel?
          </h2>
        </div>

        <div className="space-y-6">
          {tools.map((t) => (
            <div key={t.title} className="flex items-start gap-5 group">
              <div className="w-14 h-14 rounded-full bg-neon/10 border border-neon/30 flex items-center justify-center shrink-0 group-hover:bg-neon/20 transition-colors neon-border">
                {t.icon}
              </div>
              <div>
                <h3 className="font-bold text-white text-lg mb-1">{t.title}</h3>
                <p className="text-gray-400 text-sm leading-relaxed">{t.description}</p>
              </div>
            </div>
          ))}
        </div>

        <div className="mt-10">
          <a href="#apply" className="inline-flex items-center gap-2 bg-neon hover:bg-neon-pink text-white font-bold px-8 py-3.5 rounded-full transition-all hover:shadow-[0_0_30px_rgba(255,23,68,0.5)] neon-border text-sm">
            REGISTER NOW
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><circle cx="12" cy="12" r="10"/><path d="M8 12l4 4 4-4M12 8v8"/></svg>
          </a>
        </div>

        {/* Model photos strip */}
        <div className="mt-16 grid grid-cols-3 gap-4">
          <div className="rounded-2xl overflow-hidden border border-neon/10 hover:border-neon/30 transition-all">
            <img src="https://images.unsplash.com/photo-1524504388940-b1c1722653e1?w=400&h=500&fit=crop&crop=face" alt="Model with laptop" className="w-full h-48 sm:h-64 object-cover hover:scale-105 transition-transform duration-500" />
          </div>
          <div className="rounded-full overflow-hidden border-4 border-neon/20 self-center hover:border-neon/50 transition-all neon-border">
            <img src="https://images.unsplash.com/photo-1531746020798-e6953c6e8e04?w=400&h=400&fit=crop&crop=face" alt="Model" className="w-full h-48 sm:h-64 object-cover hover:scale-105 transition-transform duration-500" />
          </div>
          <div className="rounded-2xl overflow-hidden border border-neon/10 hover:border-neon/30 transition-all">
            <img src="https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400&h=500&fit=crop&crop=face" alt="Model" className="w-full h-48 sm:h-64 object-cover hover:scale-105 transition-transform duration-500" />
          </div>
        </div>
      </div>
    </section>
  );
}
