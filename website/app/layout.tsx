import type { Metadata, Viewport } from "next";
import { Archivo } from "next/font/google";
import "./globals.css";

const archivo = Archivo({ subsets: ["latin"], axes: ["wdth"], variable: "--archivo", display: "swap" });

export const metadata: Metadata = {
  title: "KOTH Client for Minecraft 1.21.11",
  description: "A free PvP and visuals client for Minecraft 1.21.11 on Fabric. More than 300 modules, a HUD you drag into place, and its own skies.",
};
export const viewport: Viewport = { themeColor: "#8fbce2" };

export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={archivo.variable}>
      <body>{children}</body>
    </html>
  );
}
