import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "XCamModels – Professional Cam Model Studio",
  description:
    "Join XCamModels and launch your career as a professional cam model. Earn serious income on your own schedule across Chaturbate, StripChat, BongaCams, and more.",
  openGraph: {
    title: "XCamModels – Professional Cam Model Studio",
    description: "Your Career. Your Terms. Join the fastest-growing cam model studio.",
    type: "website",
  },
};

export default function RootLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en" className="h-full">
      <body className="min-h-full flex flex-col antialiased">{children}</body>
    </html>
  );
}
