import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "BandwidthHub Business Dashboard",
  description: "Opt-in residential bandwidth marketplace for verified business workloads.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
