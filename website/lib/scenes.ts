import type { Shape } from "./blocks";

type V3 = [number, number, number];
type View = { pos: V3; look: V3; shift: [number, number] };
export type Scene = {
  sun: [number, number]; sunColor: string; sunPower: number; up: string; down: string; fill: number;
  zenith: string; horizon: string; cloud: string; night: number; sky: number;
  shape: Shape; fov: number; pos: V3; look: V3; shift: [number, number];
  small: View;
  /** Where the camera is by the end of a pinned section. */
  end?: View; smallEnd?: View;
};

// sun is [compass, height] in degrees; shift moves the picture by a share of the screen.
export const SCENES: Record<string, Scene> = {
  morning: {
    shape: "k",
    sun: [-52, 34], sunColor: "#fff1d8", sunPower: 3.5, up: "#cfe4f7", down: "#a9a184", fill: 1.75,
    zenith: "#6ea9dc", horizon: "#e3eef2", cloud: "#ffffff", night: 0, sky: 0,
    pos: [-40, 39, 104], look: [0, 45, 0], fov: 36, shift: [0.2, 0.02],
    small: { pos: [-46, 40, 182], look: [0, 46, 0], shift: [0, -0.23] },
  },
  noon: {
    shape: "screen",
    sun: [-20, 58], sunColor: "#fffaf0", sunPower: 3.7, up: "#d5e8fa", down: "#b1ab8c", fill: 1.9,
    zenith: "#5d9ed8", horizon: "#dcebf3", cloud: "#ffffff", night: 0, sky: 0,
    fov: 40, pos: [-74, 52, 112], look: [0, 63, 22], shift: [0.17, 0],
    end: { pos: [-6, 64, 106], look: [-1, 64, 22], shift: [0, 0.06] },
    small: { pos: [-46, 60, 136], look: [-20, 64, 22], shift: [0, -0.03] },
    smallEnd: { pos: [12, 64, 118], look: [32, 64, 28], shift: [0, 0.03] },
  },
  flight: {
    shape: "cloud",
    sun: [-40, 46], sunColor: "#fff6e6", sunPower: 3.6, up: "#d5e8fa", down: "#c3c6c4", fill: 2,
    zenith: "#5797d4", horizon: "#e6f0f4", cloud: "#ffffff", night: 0, sky: 0,
    fov: 54, pos: [0, 152, 700], look: [0, 151, 590], shift: [0, 0],
    end: { pos: [0, 152, 200], look: [0, 132, 90], shift: [0, 0] },
    small: { pos: [0, 152, 700], look: [0, 151, 590], shift: [0, 0] },
    smallEnd: { pos: [0, 152, 200], look: [0, 132, 90], shift: [0, 0] },
  },
  crystal: {
    shape: "crystal",
    sun: [-46, 40], sunColor: "#fff3df", sunPower: 3.5, up: "#d2e4f6", down: "#b5ae94", fill: 1.8,
    zenith: "#5f9fd8", horizon: "#dfebef", cloud: "#ffffff", night: 0, sky: 0,
    fov: 38, pos: [-44, 46, 98], look: [0, 50, 0], shift: [0.2, 0],
    end: { pos: [-18, 40, 96], look: [0, 50, 0], shift: [0.2, 0] },
    small: { pos: [-30, 46, 160], look: [0, 50, 0], shift: [0, -0.1] },
  },
  totem: {
    shape: "totem",
    sun: [40, 36], sunColor: "#fff0d4", sunPower: 3.5, up: "#d0e2f3", down: "#b7ac8d", fill: 1.75,
    zenith: "#6aa4d8", horizon: "#e6ebe6", cloud: "#ffffff", night: 0, sky: 0,
    fov: 38, pos: [44, 40, 96], look: [0, 50, 0], shift: [-0.2, 0],
    end: { pos: [16, 46, 94], look: [0, 50, 0], shift: [-0.2, 0] },
    small: { pos: [30, 46, 160], look: [0, 50, 0], shift: [0, -0.1] },
  },
  mace: {
    shape: "mace",
    sun: [-58, 30], sunColor: "#ffe9c4", sunPower: 3.7, up: "#cfdff0", down: "#b3a485", fill: 1.6,
    zenith: "#74a6d2", horizon: "#eee6d6", cloud: "#fffaf0", night: 0.05, sky: 0,
    fov: 38, pos: [-30, 33.6, 94], look: [0, 50, 0], shift: [0.2, 0],
    end: { pos: [-6, 60, 98], look: [0, 50, 0], shift: [0.2, 0] },
    small: { pos: [-20, 44, 160], look: [0, 50, 0], shift: [0, -0.1] },
  },
  player: {
    shape: "player",
    sun: [-50, 26], sunColor: "#ffdfb0", sunPower: 3.8, up: "#cedcec", down: "#ae9c7c", fill: 1.55,
    zenith: "#7ba5ce", horizon: "#f3e2c8", cloud: "#fff5e6", night: 0.12, sky: 0,
    fov: 38, pos: [30, 44, 92], look: [0, 50, 0], shift: [-0.2, 0],
    end: { pos: [14, 52, 90], look: [0, 50, 0], shift: [-0.2, 0] },
    small: { pos: [20, 46, 156], look: [0, 50, 0], shift: [0, -0.1] },
  },
  golden: {
    shape: "k",
    sun: [-74, 15], sunColor: "#ffc98c", sunPower: 4.3, up: "#c9cfe0", down: "#9c7f62", fill: 1.25,
    zenith: "#7f9cc4", horizon: "#f7d3a2", cloud: "#ffe9cf", night: 0.35, sky: 0,
    pos: [34, 33.6, 66], look: [2, 46, 0], fov: 52, shift: [0, 0],
    end: { pos: [-12, 33.6, 58], look: [0, 47, 0], shift: [0, 0] },
    small: { pos: [26, 33.6, 74], look: [2, 48, 0], shift: [0, 0.04] },
  },
  donut: {
    shape: "donut",
    sun: [-82, 9], sunColor: "#ff9f78", sunPower: 3.6, up: "#b9b9d6", down: "#8d7468", fill: 1.25,
    zenith: "#6c78ab", horizon: "#f4b79c", cloud: "#f3c4b4", night: 0.6, sky: 0,
    fov: 38, pos: [-26, 58, 100], look: [0, 50, 0], shift: [0.2, 0],
    end: { pos: [10, 66, 98], look: [0, 50, 0], shift: [0.2, 0] },
    small: { pos: [-14, 56, 165], look: [0, 50, 0], shift: [0, -0.1] },
  },
  night: {
    shape: "ring",
    sun: [38, 42], sunColor: "#b9c8e8", sunPower: 2.1, up: "#5a6480", down: "#2e2c30", fill: 0.75,
    zenith: "#0a0d18", horizon: "#1b1a26", cloud: "#2b2f3d", night: 1, sky: 1,
    pos: [-34, 24, 124], look: [0, 64, 0], fov: 48, shift: [0.07, 0],
    end: { pos: [30, 30, 112], look: [0, 64, 0], shift: [0.07, 0] },
    small: { pos: [-20, 27, 150], look: [0, 64, 0], shift: [0, 0] },
  },
  launcher: {
    shape: "launcher",
    sun: [58, 6], sunColor: "#ffb694", sunPower: 2.4, up: "#9aa6cc", down: "#6f6a74", fill: 1.2,
    zenith: "#39518a", horizon: "#e6b7a6", cloud: "#c9a9b4", night: 0.9, sky: 0,
    fov: 40, pos: [58, 50, 126], look: [0, 62, 22], shift: [-0.2, 0],
    end: { pos: [4, 63, 100], look: [0, 63, 22], shift: [0, 0.03] },
    small: { pos: [30, 60, 205], look: [0, 64, 22], shift: [0, -0.1] },
  },
  dawn: {
    shape: "k",
    sun: [62, 12], sunColor: "#ffd0a0", sunPower: 3.3, up: "#cbd6ea", down: "#9f9384", fill: 1.5,
    zenith: "#88aed6", horizon: "#f6e3d3", cloud: "#fff3ea", night: 0.45, sky: 0,
    pos: [62, 60, 138], look: [0, 46, 0], fov: 38, shift: [-0.24, -0.04],
    small: { pos: [40, 60, 170], look: [0, 46, 0], shift: [0, 0.26] },
  },
};

export const SKIES = [
  { id: "totality", name: "Totality", line: "A total eclipse with a living corona, and dusk on every horizon.", fog: "#3c2c38", light: "#e8b59a" },
  { id: "black_holes", name: "Black Holes", line: "Three of them, bending the stars behind their rings.", fog: "#15122a", light: "#d9b6a4" },
  { id: "saturnrise", name: "Saturnrise", line: "A ringed giant coming up over the edge of the world.", fog: "#453546", light: "#e0cbb8" },
  { id: "supernova", name: "Supernova", line: "What is left of a star, still spreading.", fog: "#131128", light: "#a8c4d8" },
];
