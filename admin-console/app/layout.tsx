import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "BandwidthHub Admin & Operations Console",
  description: "RBAC-gated operations, compliance, ledger, and payout review console.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
