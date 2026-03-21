import Image from "next/image";

const PLATFORMS = [
  { id: "cb",  name: "Chaturbate",  color: "#f90",    desc: "The world's #1 cam platform. Millions of daily viewers. We handle full account setup and token optimisation.",     badge: "Top Earner",   logo: "CB" },
  { id: "sc",  name: "StripChat",   color: "#8B2FC9", desc: "Premium European platform with VR support, high-paying users, and excellent per-minute rates.",                   badge: "High CPM",     logo: "SC" },
  { id: "mfc", name: "MyFreeCams",  color: "#0073aa", desc: "Long-running cam site with a loyal subscriber base and a strong token economy built for top earners.",             badge: "Loyal Fans",   logo: "MFC" },
  { id: "bc",  name: "BongaCams",   color: "#e8001d", desc: "Massive international audience across Europe and Latin America — perfect for building a global fanbase fast.",      badge: "Global Reach", logo: "BC" },
  { id: "sm",  name: "Streamate",   color: "#00b4d8", desc: "Private show-focused site where models consistently earn premium per-minute rates from dedicated fans.",            badge: "Premium Pay",  logo: "SM" },
  { id: "xm",  name: "Xcams/xModels", color: "#ff0080", desc: "Broadcast across Xcams, Cambabes, Webcamsex and partner networks from a single multi-platform stream.",        badge: "Multi-Network",logo: "XM" },
];

// Realistic cam model images for platform section
const MODEL_IMAGES = [
  "https://images.unsplash.com/photo-1487412720507-e7ab37603c6f?w=400&q=85",
  "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=400&q=85",
  "https://images.unsplash.com/photo-1508214751196-bcfd4ca60f91?w=400&q=85",
  "https://images.unsplash.com/photo-1531746020798-e6953c6e8e04?w=400&q=85",
  "https://images.unsplash.com/photo-1529626455594-4ff0802cfb7e?w=400&q=85",
  "https://images.unsplash.com/photo-1524504388940-b1c1722653e1?w=400&q=85",
];

export default function Platforms() {
  return (
    <section id="platforms" className="py-28 district-bg">
      <div className="max-w-7xl mx-auto px-6">
        <div className="text-center mb-16">
          <span className="inline-block text-[11px] font-black tracking-[0.2em] uppercase mb-4 neon-red">Multi-Platform Streaming</span>
          <div className="tube-h-red w-24 mx-auto mb-6" />
          <h2 className="text-5xl font-black text-white mb-4">
            Stream On The World's <span className="neon-pink">Top Platforms</span>
          </h2>
          <p className="text-white/50 text-lg max-w-xl mx-auto">
            We set you up and manage your presence across all major cam sites simultaneously — maximising your audience and income from day one.
          </p>
        </div>

        {/* Model photos grid */}
        <div className="grid grid-cols-3 sm:grid-cols-6 gap-3 mb-16">
          {MODEL_IMAGES.map((src, i) => (
            <div key={i} className="relative rounded-xl overflow-hidden img-neon-overlay aspect-[3/4]"
              style={{ border: "1px solid rgba(255,0,128,0.2)" }}>
              <Image src={src} alt={`Model ${i+1}`} fill className="object-cover object-top" unoptimized />
              <div className="absolute inset-0 scanlines" />
              {/* Red neon corner */}
              <div className="absolute top-0 left-0 w-full h-0.5"
                style={{ background: "linear-gradient(90deg, #ff0033, transparent)", boxShadow: "0 0 8px #ff0033" }} />
            </div>
          ))}
        </div>

        {/* Platform cards */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
          {PLATFORMS.map((p) => (
            <div key={p.id} className="glow-card rounded-2xl p-6 flex flex-col gap-4">
              <div className="flex items-center gap-4">
                <div className="w-12 h-12 rounded-xl flex items-center justify-center text-xs font-black text-white flex-shrink-0"
                  style={{ background: p.color, boxShadow: `0 0 16px ${p.color}66` }}>
                  {p.logo}
                </div>
                <div>
                  <h3 className="font-black text-white text-base">{p.name}</h3>
                  <span className="inline-block text-[10px] font-bold tracking-wide px-2 py-0.5 rounded mt-1"
                    style={{ background: "rgba(255,0,128,0.12)", color: "#ff0080", border: "1px solid rgba(255,0,128,0.25)" }}>
                    {p.badge}
                  </span>
                </div>
              </div>
              <p className="text-sm text-white/45 leading-relaxed">{p.desc}</p>
            </div>
          ))}
        </div>

        <p className="text-center text-white/35 text-sm mt-8">
          ℹ️ We also support Cam4, LiveJasmin, ImLive, Flirt4Free, and more on request.
        </p>
      </div>
    </section>
  );
}
