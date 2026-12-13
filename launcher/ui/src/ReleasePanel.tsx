import { useCallback, useEffect, useRef, useState } from "react";
import type { Release } from "./api";
import { ShieldIcon } from "./Icons";
import { useTilt } from "./tilt";
import { ago, date, mb, shortHash } from "./format";

/** Notes beyond this live on the Release notes page; the card never crops a line. */
const NOTES_SHOWN = 3;

/** Bottom-right glass card: what this release changes and exactly which files it ships. */
export function ReleasePanel({
  release,
  offline,
  onRetry,
  onAllNotes,
}: {
  release: Release | null;
  offline: boolean;
  onRetry: () => void;
  onAllNotes: () => void;
}) {
  const [tab, setTab] = useState<"notes" | "files">("notes");
  const card = useRef<HTMLElement>(null);
  useTilt(card);
  // Fade the bottom edge only while there is more to scroll, so the last row never looks cut off.
  const body = useRef<HTMLDivElement>(null);
  const [more, setMore] = useState(false);
  const measure = useCallback(() => {
    const el = body.current;
    setMore(!!el && el.scrollHeight - el.scrollTop - el.clientHeight > 4);
  }, []);
  useEffect(() => {
    const el = body.current;
    if (!el) return;
    el.scrollTop = 0;
    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(el);
    return () => ro.disconnect();
  }, [measure, tab, release]);

  if (!release) {
    return (
      <section className="panel release tilt" aria-label="Latest release" ref={card}>
        <header className="panel-head">
          <h2>Latest release</h2>
        </header>
        {offline ? (
          <div className="panel-empty">
            <p>GitHub can&rsquo;t be reached, and there is no saved release yet.</p>
            <button type="button" className="text-btn" onClick={onRetry}>
              Try again
            </button>
          </div>
        ) : (
          <div className="panel-empty skeleton" aria-busy="true">
            <span />
            <span />
            <span />
          </div>
        )}
      </section>
    );
  }

  // "0.3.0-alpha.3": the number leads, the pre-release tag rides beside it.
  const [num, ...rest] = release.version.split("-");
  const pre = rest.join("-");

  return (
    <section className="panel release tilt" aria-label={`Release ${release.version}`} ref={card}>
      <header className="release-head">
        <h2 className="release-ver" aria-label={`KOTH ${release.version}`}>
          <span className="ver-num">{num}</span>
          {pre ? <span className="ver-pre">{pre}</span> : null}
        </h2>
        <span className="panel-meta">{date(release.published)}</span>
      </header>
      <p className="panel-sub">
        Minecraft {release.minecraft}, Fabric Loader {release.fabricLoader}
      </p>

      <div className="tabs" role="tablist" aria-label="Release details">
        <button type="button" role="tab" aria-selected={tab === "notes"} onClick={() => setTab("notes")}>
          What&rsquo;s new
        </button>
        <button type="button" role="tab" aria-selected={tab === "files"} onClick={() => setTab("files")}>
          Files
        </button>
      </div>

      <div className={`panel-body${more ? " has-more" : ""}`} role="tabpanel" ref={body} onScroll={measure}>
        {tab === "notes" ? (
          <ul className="rows">
            {release.notes.length ? (
              release.notes.slice(0, NOTES_SHOWN).map((n) => (
                <li key={n} className="row">
                  {n}
                </li>
              ))
            ) : (
              <li className="row row-muted">No notes for this release.</li>
            )}
          </ul>
        ) : (
          <ul className="rows rows-files">
            {release.files.map((f) => (
              <li key={f.id} className="row row-file">
                <span className="file-name">{f.name}</span>
                <span className="file-meta">
                  {mb(f.size)} · <code title={f.sha256}>{shortHash(f.sha256)}</code>
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <footer className="panel-foot">
        <span className="verified">
          <ShieldIcon size={16} />
          {offline ? `Signed, saved ${ago(release.fetchedAt)}` : `Signed, checked ${ago(release.fetchedAt)}`}
        </span>
        <button type="button" className="text-btn" onClick={onAllNotes}>
          {release.notes.length > NOTES_SHOWN ? `${release.notes.length - NOTES_SHOWN} more change${release.notes.length - NOTES_SHOWN === 1 ? "" : "s"}` : "All release notes"}
        </button>
      </footer>
    </section>
  );
}
