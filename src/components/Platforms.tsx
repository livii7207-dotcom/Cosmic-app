import React from "react";

const platforms = [
  {
    name: "Stripchat",
    type: "LIVE STREAM",
    color: "neon",
    description:
      "Dive into a world of earning potential on Stripchat, where models can earn through tips, private shows, and group performances. With various revenue streams and a supportive community, success is just a webcam away.",
  },
  {
    name: "Chaturbate",
    type: "LIVE STREAM",
    color: "neon",
    description:
      "At Chaturbate, models can earn big by engaging with viewers through live shows, private sessions, and group performances. With the freedom to explore your passions, the stage is set for financial success.",
  },
  {
    name: "CAM4",
    type: "LIVE STREAM",
    color: "neon",
    description:
      "With CAM4, models have the power to earn money by performing live shows, hosting private sessions, and participating in group performances. Access comprehensive analytics to maximize your earnings.",
  },
];

const contentSites = [
  {
    name: "OnlyFans",
    type: "CONTENT",
    description:
      "Build your brand and monetize your content on the world's leading creator platform. Set your own prices, offer subscriptions, and connect directly with your most dedicated fans.",
  },
  {
    name: "Fansly",
    type: "CONTENT",
    description:
      "A creator-first platform with flexible pricing and content options. Maximize earnings while building a dedicated fan base with multiple subscription tiers.",
  },
  {
    name: "ManyVids",
    type: "CONTENT",
    description:
      "Join a vibrant community of independent creators, monetize your passion like never before, and get paid daily with unparalleled support.",
  },
];

const independentSites = [
  {
    name: "SkyPrivate",
    type: "INDEPENDENT SHOWS",
    description:
      "SkyPrivate empowers models to monetize their time through one-on-one video calls with clients, ensuring privacy and security for both parties. Take control of your earnings.",
  },
  {
    name: "CamModelDirectory",
    type: "INDEPENDENT SHOWS",
    description:
      "This camshow directory comes complete with a payment processor and a higher percentage than other sites. The complicated side of the industry is handled for you.",
  },
];

function PlatformCard({ name, type, description }: { name: string; type: string; description: string }) {
  return (
    <div className="bg-dark-800 border border-dark-400 rounded-2xl p-6 flex flex-col hover:border-neon/40 transition-all duration-300 group hover:shadow-[0_0_30px_rgba(255,23,68,0.1)]">
      {/* Logo placeholder */}
      <div className="w-full h-16 bg-dark-700 rounded-xl flex items-center justify-center mb-4 border border-dark-400 group-hover:border-neon/20">
        <span className="text-xl font-black text-white">{name}</span>
      </div>
      <h3 className="font-bold text-white text-center">{name}</h3>
      <p className="text-neon font-bold text-sm text-center mb-3">{type}</p>
      <p className="text-gray-400 text-sm text-center leading-relaxed flex-1">{description}</p>
      <a href="#apply" className="mt-5 inline-flex items-center justify-center gap-2 bg-neon/10 border border-neon/30 text-neon font-bold text-sm px-5 py-2.5 rounded-full hover:bg-neon hover:text-white transition-all">
        LEARN MORE
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M5 12h14M12 5l7 7-7 7"/></svg>
      </a>
    </div>
  );
}

export default function Platforms() {
  return (
    <div id="platforms">
      {/* Live Stream Websites */}
      <section className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
        <div className="absolute inset-0 bg-gradient-to-br from-dark-900 via-dark-800 to-dark-900" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_50%_0%,rgba(255,23,68,0.08),transparent_50%)]" />

        {/* Neon tube accent line */}
        <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/60 to-transparent" />

        <div className="relative max-w-6xl mx-auto">
          <div className="mb-12">
            <p className="text-neon font-bold text-sm tracking-widest uppercase mb-2 neon-text">Daily Pay For</p>
            <h2 className="text-3xl md:text-5xl font-black text-white">Live Stream Websites</h2>
            <p className="text-gray-400 mt-4 max-w-2xl leading-relaxed">
              Join our daily pay studio at XCamModels and elevate your earnings on Stripchat, Chaturbate, and CAM4! With our support, you&apos;ll unlock the potential for higher payouts, reliable daily payments, and the freedom to thrive on these leading live stream platforms.
            </p>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {platforms.map((p) => <PlatformCard key={p.name} {...p} />)}
          </div>
        </div>
      </section>

      {/* Content Selling Websites */}
      <section className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
        <div className="absolute inset-0 bg-gradient-to-br from-dark-800 via-[#150a18] to-dark-800" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_30%_50%,rgba(255,23,68,0.06),transparent_50%)]" />
        <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/40 to-transparent" />

        <div className="relative max-w-6xl mx-auto">
          <div className="mb-12">
            <p className="text-neon font-bold text-sm tracking-widest uppercase mb-2 neon-text">Daily Pay For</p>
            <h2 className="text-3xl md:text-5xl font-black text-white">Content Selling Websites</h2>
            <p className="text-gray-400 mt-4 max-w-2xl leading-relaxed">
              Maximize your content earnings with our daily pay studio on OnlyFans, Fansly, and ManyVids. Experience the power of daily payouts, top-tier support, and unmatched flexibility.
            </p>
          </div>

          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-6">
            {contentSites.map((p) => <PlatformCard key={p.name} {...p} />)}
          </div>
        </div>
      </section>

      {/* Independent Shows */}
      <section className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
        <div className="absolute inset-0 bg-gradient-to-br from-dark-900 via-dark-800 to-dark-900" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_70%_50%,rgba(255,23,68,0.06),transparent_50%)]" />
        <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/40 to-transparent" />

        <div className="relative max-w-6xl mx-auto">
          <div className="mb-12">
            <p className="text-neon font-bold text-sm tracking-widest uppercase mb-2 neon-text">Daily Pay For</p>
            <h2 className="text-3xl md:text-5xl font-black text-white">Independent Shows Websites</h2>
            <p className="text-gray-400 mt-4 max-w-2xl leading-relaxed">
              Boost your income with XCamModels&apos; daily pay studio on SkyPrivate and CamModelDirectory! Enjoy the convenience of daily payouts and access to high-paying opportunities.
            </p>
          </div>

          <div className="grid sm:grid-cols-2 gap-6 max-w-3xl">
            {independentSites.map((p) => <PlatformCard key={p.name} {...p} />)}
          </div>
        </div>
      </section>

      {/* Daily Pay Card */}
      <section className="px-4 sm:px-6 lg:px-8 py-12">
        <div className="max-w-sm mx-auto bg-gradient-to-br from-neon/20 via-dark-600 to-dark-800 rounded-2xl p-8 text-center border border-neon/30 neon-box">
          <p className="text-neon font-bold text-sm">Daily Pay with XCamModels</p>
          <p className="text-white text-lg font-bold mt-3 leading-relaxed">
            Your earnings are recorded and paid automatically every day via the XCamModels CamModelPay platform.
          </p>
          <a href="#apply" className="inline-flex items-center justify-center gap-2 bg-neon hover:bg-neon-pink text-white font-bold text-sm px-6 py-3 rounded-full mt-6 transition-all hover:shadow-[0_0_30px_rgba(255,23,68,0.5)]">
            START NOW!
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M5 12h14M12 5l7 7-7 7"/></svg>
          </a>
        </div>
      </section>
    </div>
  );
}
