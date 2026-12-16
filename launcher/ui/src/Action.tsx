import { useLayoutEffect, useRef, useState } from "react";
import type { Progress } from "./api";
import { DownloadIcon, LauncherIcon, PlayIcon, RefreshIcon } from "./Icons";
import { mb } from "./format";

export type ActionMode = "checking" | "choose" | "choose-profile" | "install" | "update" | "play" | "starting";

const STAGES = [
  { key: "download", label: "Download" },
  { key: "verify", label: "Verify" },
  { key: "install", label: "Install" },
] as const;

const order = { resolve: 0, download: 1, verify: 2, install: 3, done: 4 } as const;

/** The whole install as one number: the button's track and the hill's lanterns both follow it. */
export function overall(p: Progress) {
  switch (p.stage) {
    case "resolve":
      return 0.03;
    case "download":
      return 0.05 + 0.75 * (p.total ? p.done / p.total : 0);
    case "verify":
      return 0.86;
    case "install":
      return 0.94;
    case "done":
      return 1;
  }
}

function stageLine(p: Progress, where: string) {
  switch (p.stage) {
    case "resolve":
      return { title: "Preparing", detail: "Reading the signed release" };
    case "download":
      return { title: "Downloading", detail: p.file ?? "" };
    case "verify":
      return { title: "Verifying", detail: "Signature and SHA-256" };
    case "install":
      return { title: `Installing into ${where}`, detail: p.file ?? "" };
    case "done":
      return { title: "Ready", detail: "" };
  }
}

/**
 * The primary action. While work runs, a pipeline track opens out of the button across the whole action
 * row (clip-path), names each stage and file, then folds back into the button.
 */
export function Action({
  mode,
  version,
  where,
  progress,
  onAct,
}: {
  mode: ActionMode;
  version: string | null;
  where: string;
  progress: Progress | null;
  onAct: () => void;
}) {
  const btn = useRef<HTMLButtonElement>(null);
  const [btnW, setBtnW] = useState(260);
  useLayoutEffect(() => {
    if (btn.current) setBtnW(btn.current.offsetWidth);
  }, [mode, version]);

  const busy = progress !== null;
  const label =
    mode === "checking"
      ? "Checking…"
      : mode === "choose"
        ? "Choose a launcher"
        : mode === "choose-profile"
          ? "Choose a profile"
          : mode === "install"
            ? "Install KOTH"
            : mode === "update"
              ? "Update KOTH"
              : mode === "starting"
                ? "Starting…"
                : "Play";
  const icon =
    mode === "install" ? <DownloadIcon size={22} /> : mode === "update" ? <RefreshIcon size={22} /> : mode === "choose" || mode === "choose-profile" ? <LauncherIcon size={22} /> : <PlayIcon size={22} />;

  const frac = progress ? overall(progress) : 0;
  const line = progress ? stageLine(progress, where) : null;
  const pct = Math.round(frac * 100);

  return (
    <>
      <button
        ref={btn}
        type="button"
        className={`primary mode-${mode}`}
        onClick={onAct}
        disabled={busy || mode === "checking" || mode === "starting"}
        aria-describedby={busy ? "pipeline-status" : undefined}
      >
        <span className="primary-icon">{icon}</span>
        <span className="primary-label">{label}</span>
      </button>

      <div
        className={`pipeline${busy ? " is-open" : ""}${progress?.stage === "done" ? " is-done" : ""}`}
        style={{ "--btn-w": `${btnW}px`, "--frac": frac } as React.CSSProperties}
        aria-hidden={!busy}
      >
        <div className="pipeline-fill" />
        <div className="pipeline-body">
          <div className="pipeline-text" id="pipeline-status" role="status" aria-live="polite">
            <strong>{line?.title}</strong>
            <span>{line?.detail}</span>
          </div>
          <div className="pipeline-side">
            <span className="pipeline-num">
              {progress?.stage === "download" && progress.total ? `${mb(progress.done)} / ${mb(progress.total)}` : `${pct}%`}
            </span>
            <ol className="stages" aria-label="Stages">
              {STAGES.map((s, i) => {
                const now = progress ? order[progress.stage] : 0;
                const state = now > i + 1 ? "done" : now === i + 1 ? "active" : "todo";
                return (
                  <li key={s.key} className={`stage stage-${state}`}>
                    {s.label}
                  </li>
                );
              })}
            </ol>
          </div>
        </div>
      </div>
    </>
  );
}
