import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "XCamModels — Professional Cam Model Studio | Daily Pay",
  description:
    "Join XCamModels studio and earn daily on Chaturbate, Stripchat, CAM4 and more. Professional support, daily payouts, work from home.",
  keywords: [
    "cam model studio", "webcam model", "chaturbate studio",
    "stripchat studio", "cam model daily pay", "XCamModels",
  ],
  metadataBase: new URL("https://xcammodels.com"),
  alternates: {
    canonical: "https://xcammodels.com",
  },
  openGraph: {
    title: "XCamModels — Professional Cam Model Studio",
    description: "Daily payouts. Real support. Work on top cam sites.",
    type: "website",
    siteName: "XCamModels",
    url: "https://xcammodels.com",
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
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
