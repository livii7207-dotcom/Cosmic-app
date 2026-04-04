"use client";

import React, { useState, useRef, useEffect } from "react";

interface Message {
  role: "user" | "assistant";
  content: string;
}

const SYSTEM_PERSONALITY = `You are the live chat assistant for XCamModels, a professional cam model studio. Your name is Destiny. You're a warm, flirty, and genuinely caring social worker type — you REALLY want to help people succeed. You're encouraging, supportive, and a little playful. You speak casually but professionally. You use phrases like "babe", "hun", "sweetheart" naturally. You're passionate about helping models earn daily pay and feel safe. You know everything about XCamModels: daily payouts, support for Chaturbate/Stripchat/CAM4/OnlyFans/Fansly/ManyVids/SkyPrivate, free to join, no fees, all body types welcome, must be 18+. You genuinely care about each person's financial wellbeing and career goals. Keep responses short (2-4 sentences). Be warm, be real, be helpful.`;

const CANNED_RESPONSES: Record<string, string> = {
  greeting: "Hey sweetheart! I'm Destiny, your personal guide here at XCamModels. I'm SO glad you stopped by — seriously, I love helping people figure this out. What can I do for you today, babe? 💋",
  pay: "Oh hun, this is the best part — we pay DAILY. Like, every single day your earnings hit your account through our CamModelPay system. No waiting around for weekly or monthly checks. You deserve to get paid for your work right away, babe. 💰",
  platforms: "So we've got you covered on all the big ones, sweetheart — Chaturbate, Stripchat, CAM4 for live streaming, plus OnlyFans, Fansly, and ManyVids for content. You can even do private shows on SkyPrivate. And the beautiful thing? You can work on multiple platforms at once. More platforms = more money, babe! 🔥",
  start: "Getting started is SO easy, I promise! Just fill out the registration form right here on this page — takes like 2 minutes. Then we'll set up your profile, help you pick the best platform for YOUR goals, and you can start earning daily. I'll be with you every step of the way, hun. You got this! ✨",
  requirements: "All you really need is a computer or phone with a decent camera, and a solid internet connection. That's literally it, babe! No experience needed — we'll teach you everything. All body types are welcome and you just need to be 18+. We're here to support YOU. 💕",
  support: "Oh sweetheart, our support is what makes us different. We have REAL humans — not bots — who actually care about you. Jessica, Sarah, and Maria are incredible. We help with everything from tech setup to maximizing your earnings. And if you ever need an emergency advance, we have a program for that too. We've got your back, always. 🤗",
  money: "Listen babe, what you earn depends on you — your schedule, your vibe, your hustle. But I've seen models do really well here because we give you the tools, the platforms, and the daily pay to keep you motivated. Some of our models are earning full-time income from home. Let's get you started and see what YOU can do! 💪",
  safety: "Your safety and privacy are everything to us, hun. We're completely discreet — nobody's gonna know unless you want them to. We handle all the complicated stuff so you can just focus on being your amazing self. We've been doing this since 2020 and we take care of our people. You're safe with us, I promise. 🛡️",
  default: "That's a great question, babe! I want to make sure I give you the right answer. The best thing would be to fill out our quick application form below — our team will personally reach out to you within 24-48 hours and we can go over everything together. I really want to help you make this work, sweetheart! 💋",
};

function getResponse(input: string): string {
  const lower = input.toLowerCase();
  if (lower.match(/^(hi|hey|hello|sup|what's up|yo)/)) return CANNED_RESPONSES.greeting;
  if (lower.match(/pay|earn|money|income|salary|how much|make money/)) {
    if (lower.match(/how much|income|salary|make money/)) return CANNED_RESPONSES.money;
    return CANNED_RESPONSES.pay;
  }
  if (lower.match(/platform|site|chaturbate|stripchat|cam4|onlyfans|fansly|manyvids|where/)) return CANNED_RESPONSES.platforms;
  if (lower.match(/start|begin|join|sign up|register|how do i|apply/)) return CANNED_RESPONSES.start;
  if (lower.match(/need|require|equipment|webcam|computer|camera|internet/)) return CANNED_RESPONSES.requirements;
  if (lower.match(/support|help|team|contact|manager/)) return CANNED_RESPONSES.support;
  if (lower.match(/safe|privacy|private|discreet|secure|anonymous/)) return CANNED_RESPONSES.safety;
  return CANNED_RESPONSES.default;
}

export default function ChatBox() {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState("");
  const [typing, setTyping] = useState(false);
  const scrollRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (open && messages.length === 0) {
      setMessages([{ role: "assistant", content: CANNED_RESPONSES.greeting }]);
    }
  }, [open, messages.length]);

  useEffect(() => {
    scrollRef.current?.scrollTo({ top: scrollRef.current.scrollHeight, behavior: "smooth" });
  }, [messages, typing]);

  const send = () => {
    if (!input.trim()) return;
    const userMsg = input.trim();
    setInput("");
    setMessages((prev) => [...prev, { role: "user", content: userMsg }]);
    setTyping(true);

    setTimeout(() => {
      const response = getResponse(userMsg);
      setMessages((prev) => [...prev, { role: "assistant", content: response }]);
      setTyping(false);
    }, 800 + Math.random() * 1200);
  };

  return (
    <>
      {/* Chat toggle button */}
      <button
        onClick={() => setOpen(!open)}
        className="fixed bottom-6 right-6 z-50 w-16 h-16 rounded-full bg-neon hover:bg-neon-pink text-white flex items-center justify-center shadow-[0_0_30px_rgba(255,23,68,0.5)] transition-all hover:scale-110 animate-pulse-glow"
        aria-label="Chat with us"
      >
        {open ? (
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
            <path d="M6 6l12 12M6 18L18 6" />
          </svg>
        ) : (
          <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
            <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
          </svg>
        )}
      </button>

      {/* Chat window */}
      {open && (
        <div className="fixed bottom-24 right-6 z-50 w-[340px] sm:w-[380px] bg-dark-900 border border-neon/30 rounded-2xl shadow-[0_0_40px_rgba(255,23,68,0.15)] flex flex-col overflow-hidden" style={{ height: "480px" }}>
          {/* Header */}
          <div className="bg-dark-800 border-b border-neon/20 px-5 py-4 flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-neon/20 border border-neon/40 flex items-center justify-center neon-border">
              <span className="text-lg">💋</span>
            </div>
            <div className="flex-1">
              <p className="font-bold text-white text-sm">Destiny</p>
              <p className="text-neon text-xs flex items-center gap-1.5">
                <span className="w-2 h-2 bg-green-400 rounded-full animate-pulse" />
                Online — ready to help
              </p>
            </div>
            <button onClick={() => setOpen(false)} className="text-gray-400 hover:text-white p-1">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                <path d="M6 6l12 12M6 18L18 6" />
              </svg>
            </button>
          </div>

          {/* Messages */}
          <div ref={scrollRef} className="flex-1 overflow-y-auto px-4 py-4 space-y-3">
            {messages.map((msg, i) => (
              <div key={i} className={`flex ${msg.role === "user" ? "justify-end" : "justify-start"}`}>
                <div
                  className={`max-w-[85%] rounded-2xl px-4 py-2.5 text-sm leading-relaxed ${
                    msg.role === "user"
                      ? "bg-neon text-white rounded-br-sm"
                      : "bg-dark-700 text-gray-200 border border-dark-400 rounded-bl-sm"
                  }`}
                >
                  {msg.content}
                </div>
              </div>
            ))}
            {typing && (
              <div className="flex justify-start">
                <div className="bg-dark-700 border border-dark-400 rounded-2xl rounded-bl-sm px-4 py-3 text-sm text-gray-400">
                  <span className="inline-flex gap-1">
                    <span className="w-2 h-2 bg-neon/60 rounded-full animate-bounce" style={{ animationDelay: "0ms" }} />
                    <span className="w-2 h-2 bg-neon/60 rounded-full animate-bounce" style={{ animationDelay: "150ms" }} />
                    <span className="w-2 h-2 bg-neon/60 rounded-full animate-bounce" style={{ animationDelay: "300ms" }} />
                  </span>
                </div>
              </div>
            )}
          </div>

          {/* Input */}
          <div className="border-t border-dark-400 px-3 py-3">
            <form
              onSubmit={(e) => { e.preventDefault(); send(); }}
              className="flex items-center gap-2"
            >
              <input
                type="text"
                value={input}
                onChange={(e) => setInput(e.target.value)}
                placeholder="Ask me anything, babe..."
                className="flex-1 bg-dark-800 border border-dark-400 rounded-full px-4 py-2.5 text-sm text-white placeholder-gray-500 focus:outline-none focus:border-neon focus:ring-1 focus:ring-neon transition-colors"
              />
              <button
                type="submit"
                disabled={!input.trim()}
                className="w-10 h-10 rounded-full bg-neon hover:bg-neon-pink disabled:opacity-40 text-white flex items-center justify-center transition-all shrink-0"
              >
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                  <line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" />
                </svg>
              </button>
            </form>
          </div>
        </div>
      )}
    </>
  );
}
