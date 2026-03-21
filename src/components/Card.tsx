import React from "react";

interface CardProps {
  icon: React.ReactNode;
  title: string;
  description: string;
}

export default function Card({ icon, title, description }: CardProps) {
  return (
    <div className="group relative bg-dark-700 border border-dark-400 rounded-2xl p-6 md:p-8 transition-all duration-300 hover:border-pink-500/50 hover:shadow-[0_0_32px_rgba(255,46,159,0.1)]">
      <div className="w-14 h-14 rounded-xl bg-pink-500/10 flex items-center justify-center mb-5 text-pink-500 text-2xl group-hover:bg-pink-500/20 transition-colors duration-300">
        {icon}
      </div>
      <h3 className="text-xl font-bold text-white mb-3">{title}</h3>
      <p className="text-gray-400 leading-relaxed">{description}</p>
    </div>
  );
}
