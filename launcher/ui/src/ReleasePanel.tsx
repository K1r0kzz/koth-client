import { useCallback, useEffect, useRef, useState } from "react";
import type { Release } from "./api";
import { CloseIcon, ShieldIcon } from "./Icons";
import { ago, date, mb, shortHash, versionName } from "./format";

/** Notes beyond this live on the Release notes page; the card never crops a line. */
const NOTES_SHOWN = 3;

/** Opens above the dock: what this release changes and exactly which files it ships. */
export function ReleasePanel({
  release,
  offline,
  onRetry,
  onAllNotes,
  onClose,
}: {
  release: Release | null;
  offline: boolean;
  onRetry: () => void;
  onAllNotes: () => void;
  onClose: () => void;
}) {
  const [tab, setTab] = useState<"notes" | "files">("notes");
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

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    addEventListener("keydown", onKey);
    return () => removeEventListener("keydown", onKey);
  }, [onClose]);

  const close = (
    <button type="button" className="card-close" aria-label="Close" onClick={onClose}>
      <CloseIcon size={16} />
    </button>
  );

  if (!release) {
    return (
      <section className="panel release" id="release-card" aria-label="Latest release">
        <header className="release-head">
          <h2 className="release-ver">Latest release</h2>
          {close}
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

  // "Beta v2" leads and the full number rides beside it.
  const name = versionName(release.version);
  const number = name === release.version ? "" : release.version.split("-")[0];

  return (
    <section className="panel release" id="release-card" aria-label={`Release ${name}`}>
      <header className="release-head">
        <h2 className="release-ver" aria-label={`KOTH ${name}`}>
          <span className="ver-num">{name}</span>
          {number ? <span className="ver-pre">{number}</span> : null}
        </h2>
        {close}
      </header>
      <p className="panel-sub">
        {date(release.published)}, for Minecraft {release.minecraft}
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
                  <span className="row-text" title={n}>
                    {n}
                  </span>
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
