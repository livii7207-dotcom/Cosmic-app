import React from "react";

const posts = [
  {
    image: "https://images.unsplash.com/photo-1611162616305-c69b3fa7fbe0?w=400&h=250&fit=crop",
    title: "The Secret Psychology Behind High-Earning Cam Models",
    excerpt: "What makes viewers tip and come back? Why do some cam models earn consistently while others struggle — even with similar looks or equipment? The answer is not luck...",
  },
  {
    image: "https://images.unsplash.com/photo-1516321497487-e288fb19713f?w=400&h=250&fit=crop",
    title: "How to Crush Your First Cam Show: The Proven Beginner-to-Pro Guide",
    excerpt: "Your first cam show can feel exciting, overwhelming, and even intimidating. Every successful cam model remembers the nerves before pressing \"Go Live.\" The good news? With the right preparation...",
  },
  {
    image: "https://images.unsplash.com/photo-1553877522-43269d4ea984?w=400&h=250&fit=crop",
    title: "Why Your Earnings Might Be Lower Than Expected — Real Cases",
    excerpt: "If you've ever logged in after a long day of streaming only to see that your earnings are lower than you expected, you're not alone. Across communities...",
  },
];

export default function Blog() {
  return (
    <section className="relative px-4 sm:px-6 lg:px-8 py-16 md:py-24 overflow-hidden">
      <div className="absolute inset-0 bg-dark-950" />
      <div className="absolute top-0 left-0 right-0 h-[2px] bg-gradient-to-r from-transparent via-neon/30 to-transparent" />

      <div className="relative max-w-6xl mx-auto">
        <div className="mb-12">
          <p className="text-neon font-bold text-sm tracking-widest uppercase mb-2 neon-text">
            Tips and Tricks for Cammodels
          </p>
          <h2 className="text-3xl md:text-4xl font-black text-white">
            Take a look at our blog
          </h2>
        </div>

        <div className="space-y-8">
          {posts.map((post) => (
            <div key={post.title} className="flex flex-col sm:flex-row gap-6 bg-dark-800/50 border border-dark-400 rounded-2xl overflow-hidden hover:border-neon/30 transition-all group">
              <div className="sm:w-72 shrink-0 overflow-hidden">
                <img
                  src={post.image}
                  alt={post.title}
                  className="w-full h-48 sm:h-full object-cover group-hover:scale-105 transition-transform duration-500"
                />
              </div>
              <div className="p-6 flex flex-col justify-center">
                <h3 className="text-xl font-bold text-white mb-3 group-hover:text-neon transition-colors">
                  {post.title}
                </h3>
                <p className="text-gray-400 text-sm leading-relaxed">{post.excerpt}</p>
              </div>
            </div>
          ))}
        </div>

        <div className="text-center mt-10">
          <a href="#" className="inline-flex items-center justify-center border-2 border-neon/40 text-neon hover:bg-neon hover:text-white font-bold text-sm px-8 py-3 rounded-full transition-all">
            ALL POSTS
          </a>
        </div>
      </div>
    </section>
  );
}
