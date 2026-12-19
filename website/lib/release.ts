// The published builds. Change these when a new one goes out.
const REPO = "https://github.com/K1r0kzz/koth-client";
export const DISCORD = "https://discord.gg/hvVKFmf2f";
export const RELEASES = `${REPO}/releases`;
export const SOURCE = { url: REPO, zip: `${REPO}/archive/refs/tags/v0.3.0-beta.3.zip` };
export const CLIENT = {
  name: "Beta v3",
  file: "koth-client-fabric-0.3.0-beta.3.jar",
  url: `${REPO}/releases/download/v0.3.0-beta.3/koth-client-fabric-0.3.0-beta.3.jar`,
  size: "58 MB",
  sha256: "f2a4868bf8a0a30502f837b5abb6385d68eb0faee699ec937d54a19efdd796ab",
};
// The edition with the Dashboard and the World GUI.
export const DASHBOARD = { url: `${REPO}/releases/download/v0.3.0-beta.3/koth-client-fabric-0.3.0-beta.3-dashboard.jar`, size: "58 MB" };
export const LAUNCHER = {
  url: `${REPO}/releases/download/launcher-v0.2.0/KOTH-Launcher_0.2.0_x64-setup.exe`,
  size: "5 MB",
};
