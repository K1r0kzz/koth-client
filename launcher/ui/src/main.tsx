import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import "@fontsource-variable/sora";
import "@fontsource-variable/inter";
import "@fontsource-variable/inter/opsz-italic.css";
import "./styles.css";
import { App } from "./App";

if (new URLSearchParams(location.search).has("capture")) document.documentElement.classList.add("capture");

// The launcher is a desktop window, not a document: no browser context menu outside text fields.
document.addEventListener("contextmenu", (e) => {
  const el = e.target as HTMLElement;
  if (!el.closest("input, textarea, [contenteditable=true]")) e.preventDefault();
});

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
