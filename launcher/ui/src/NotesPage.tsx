import { useEffect, useState } from "react";
import { api, asLauncherError, type HistoryEntry, type LauncherError } from "./api";
import { ExternalIcon } from "./Icons";
import { date, versionName } from "./format";

/** Release history from GitHub, newest first. Bodies are plain markdown lists; render lines, not HTML. */
export function NotesPage({ current }: { current: string | null }) {
  const [items, setItems] = useState<HistoryEntry[] | null>(null);
  const [error, setError] = useState<LauncherError | null>(null);

  const load = () => {
    setError(null);
    api.releaseHistory().then(setItems, (e) => setError(asLauncherError(e)));
  };
  useEffect(load, []);

  return (
    <section className="page page-notes" aria-labelledby="notes-title">
      <h1 id="notes-title">Release notes</h1>
      {error ? (
        <div className="page-empty">
          <p>Couldn&rsquo;t load the release history: {error.message}</p>
          <button type="button" className="text-btn" onClick={load}>
            Try again
          </button>
        </div>
      ) : !items ? (
        <div className="page-empty skeleton" aria-busy="true">
          <span />
          <span />
          <span />
        </div>
      ) : items.length === 0 ? (
        <p className="page-empty">No releases published yet.</p>
      ) : (
        <ol className="timeline">
          {items.map((r) => {
            const lines = r.body
              .split(/\r?\n/)
              .map((l) => l.replace(/^\s*[-*]\s+/, "").trim())
              .filter(Boolean);
            const isCurrent = current !== null && r.tag.replace(/^v/, "") === current;
            return (
              <li key={r.tag} className={`entry${isCurrent ? " is-current" : ""}`}>
                <header>
                  <h2>{versionName(r.tag.replace(/^v/, ""))}</h2>
                  {isCurrent ? <span className="tag">Installed</span> : null}
                  <time dateTime={r.published}>{date(r.published)}</time>
                </header>
                <ul>
                  {lines.map((l, i) => (
                    <li key={i}>{l}</li>
                  ))}
                </ul>
                <button type="button" className="text-btn" onClick={() => api.openUrl(r.url).catch(() => {})}>
                  On GitHub <ExternalIcon size={14} />
                </button>
              </li>
            );
          })}
        </ol>
      )}
    </section>
  );
}
