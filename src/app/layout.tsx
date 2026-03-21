import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "XCamModels — Professional Cam Model Agency | Your Career. Your Terms.",
  description:
    "Join XCamModels and launch your career as a professional cam model. Earn serious income on your own schedule with professional support on Chaturbate, Stripchat, and more.",
  keywords: [
    "cam model agency",
    "webcam model",
    "streaming career",
    "chaturbate studio",
    "stripchat studio",
    "cam model studio",
    "XCamModels",
  ],
  openGraph: {
    title: "XCamModels — Professional Cam Model Agency",
    description:
      "Your Career. Your Terms. Join a professional agency built for ambitious women.",
    type: "website",
    locale: "en_US",
    siteName: "XCamModels",
  },
  twitter: {
    card: "summary_large_image",
    title: "XCamModels — Professional Cam Model Agency",
    description:
      "Your Career. Your Terms. Join a professional agency built for ambitious women.",
  },
  robots: {
    index: true,
    follow: true,
  },
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="en">
      <head>
        <link rel="preconnect" href="https://fonts.googleapis.com" />
        <link rel="preconnect" href="https://fonts.gstatic.com" crossOrigin="anonymous" />
        <link
          href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800;900&display=swap"
          rel="stylesheet"
        />
      </head>
      <body className="antialiased">{children}</body>
    </html>
  );
}
