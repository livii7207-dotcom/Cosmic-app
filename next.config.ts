import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  reactStrictMode: true,
  output: "export",
  basePath: "/Cosmic-app",
  images: {
    unoptimized: true,
  },
};

export default nextConfig;
