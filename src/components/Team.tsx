import React from "react";

const team = [
  {
    name: "Jessica",
    role: "OWNER AND CEO",
    task: "Interviews",
    contacts: ["email", "discord"],
  },
  {
    name: "Sarah",
    role: "PROGRAM MANAGER",
    task: "Questions",
    contacts: ["email"],
  },
  {
    name: "Maria",
    role: "ACCOUNTS MANAGER",
    task: "Support",
    contacts: ["email", "skype"],
  },
];

function ContactIcon({ type }: { type: string }) {
  if (type === "email") return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon"><path d="M4 4h16c1.1 0 2 .9 2 2v12c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2V6c0-1.1.9-2 2-2z"/><polyline points="22,6 12,13 2,6"/></svg>
  );
  if (type === "discord") return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" className="text-neon"><path d="M20.317 4.37a19.791 19.791 0 0 0-4.885-1.515.074.074 0 0 0-.079.037c-.21.375-.444.864-.608 1.25a18.27 18.27 0 0 0-5.487 0 12.64 12.64 0 0 0-.617-1.25.077.077 0 0 0-.079-.037A19.736 19.736 0 0 0 3.677 4.37a.07.07 0 0 0-.032.027C.533 9.046-.32 13.58.099 18.057a.082.082 0 0 0 .031.057 19.9 19.9 0 0 0 5.993 3.03.078.078 0 0 0 .084-.028c.462-.63.874-1.295 1.226-1.994a.076.076 0 0 0-.041-.106 13.107 13.107 0 0 1-1.872-.892.077.077 0 0 1-.008-.128 10.2 10.2 0 0 0 .372-.292.074.074 0 0 1 .077-.01c3.928 1.793 8.18 1.793 12.062 0a.074.074 0 0 1 .078.01c.12.098.246.198.373.292a.077.077 0 0 1-.006.127 12.299 12.299 0 0 1-1.873.892.077.077 0 0 0-.041.107c.36.698.772 1.362 1.225 1.993a.076.076 0 0 0 .084.028 19.839 19.839 0 0 0 6.002-3.03.077.077 0 0 0 .032-.054c.5-5.177-.838-9.674-3.549-13.66a.061.061 0 0 0-.031-.03z"/></svg>
  );
  return (
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="text-neon"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72"/></svg>
  );
}

export default function Team() {
  return (
    <section id="team" className="relative overflow-hidden">
      <div className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24">
        <div className="absolute inset-0 bg-gradient-to-br from-dark-800 via-[#180a10] to-dark-900" />
        <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_50%_80%,rgba(255,23,68,0.08),transparent_50%)]" />
        <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/40 to-transparent" />

        <div className="relative max-w-6xl mx-auto">
          <div className="grid md:grid-cols-2 gap-12 items-center mb-12">
            <div>
              <h2 className="text-4xl md:text-5xl font-black">
                <span className="text-neon neon-text">Meet our</span><br />
                <span className="text-white">Team</span>
              </h2>
              <p className="text-gray-400 mt-6 leading-relaxed max-w-lg">
                XCamModels is reshaping the camming landscape, prioritizing fair pay, transparency, and unwavering support for our models. Our daily pay program guarantees financial stability and independence, empowering individuals to thrive in a flexible and respectful environment. Join us to experience why thousands of models trust XCamModels for top earnings, daily payouts, and a community that values your dignity and success.
              </p>
              <a href="#apply" className="inline-flex items-center gap-2 bg-dark-600 border border-neon/30 hover:bg-neon/10 text-white font-bold text-sm px-6 py-3 rounded-full mt-6 transition-all">
                MORE ABOUT US
              </a>
            </div>

            {/* Team illustration area */}
            <div className="relative rounded-2xl overflow-hidden border border-neon/20 neon-box">
              <img
                src="https://images.unsplash.com/photo-1522071820081-009f0129c71c?w=600&h=400&fit=crop"
                alt="Our team working together"
                className="w-full h-72 object-cover opacity-70"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-dark-950 via-dark-950/40 to-transparent" />
              <div className="absolute inset-0 bg-neon/5" />
            </div>
          </div>

          {/* Team cards */}
          <div className="grid sm:grid-cols-3 gap-6">
            {team.map((m) => (
              <div key={m.name} className="bg-dark-800/80 border border-dark-400 rounded-2xl p-6 text-center hover:border-neon/40 transition-all">
                <h3 className="text-xl font-bold text-white">{m.name}</h3>
                <p className="text-neon font-bold text-sm mt-1">{m.role}</p>
                <div className="flex items-center justify-center gap-3 mt-4">
                  {m.contacts.map((c) => (
                    <div key={c} className="w-8 h-8 rounded-full bg-neon/10 border border-neon/20 flex items-center justify-center">
                      <ContactIcon type={c} />
                    </div>
                  ))}
                </div>
                <p className="text-gray-400 text-sm mt-3">{m.task}</p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
