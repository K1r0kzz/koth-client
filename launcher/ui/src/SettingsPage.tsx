import { isCompatibleProfile } from "./format";
import { ACCENTS, THEMES, themeById, type AccentId, type ThemeId } from "./themes";
import { useEffect, useState } from "react";
import { api, asLauncherError, type LauncherError, type Settings, type Target } from "./api";
import { FolderIcon } from "./Icons";

function Switch({ checked, onChange, label, hint }: { checked: boolean; onChange: (v: boolean) => void; label: string; hint: string }) {
  return (
    <label className="setting">
      <span className="setting-text">
        <strong>{label}</strong>
        <span>{hint}</span>
      </span>
      <input type="checkbox" role="switch" className="switch" checked={checked} onChange={(e) => onChange(e.target.checked)} />
    </label>
  );
}

function profileCount(profiles: { gameVersion: string | null; loader: string | null }[]) {
  const ok = profiles.filter(isCompatibleProfile).length;
  return `${profiles.length} profile${profiles.length === 1 ? "" : "s"}, ${ok ? `${ok} can run KOTH` : "none on Fabric 1.21.11"}`;
}

export function SettingsPage({
  settings,
  targets,
  busy,
  onSettings,
  onSelfUpdateCheck,
  selfUpdateNote,
  onUninstalled,
  theme,
  onTheme,
  accent,
  onAccent,
}: {
  settings: Settings;
  targets: Target[];
  busy: boolean;
  onSettings: (s: Settings) => void;
  onSelfUpdateCheck: () => void;
  selfUpdateNote: string | null;
  onUninstalled: () => void;
  theme: ThemeId;
  onTheme: (id: ThemeId) => void;
  accent: AccentId;
  onAccent: (id: AccentId) => void;
}) {
  const [info, setInfo] = useState<{ version: string; dataDir: string } | null>(null);
  const [confirm, setConfirm] = useState(false);
  const [removing, setRemoving] = useState(false);
  const [error, setError] = useState<LauncherError | null>(null);
  useEffect(() => {
    api.appInfo().then(setInfo, () => {});
  }, []);

  const target = targets.find((t) => t.id === settings.target) ?? null;
  const set = (patch: Partial<Settings>) => onSettings({ ...settings, ...patch });

  const uninstall = async () => {
    if (!target || removing || busy) return;
    setError(null);
    setRemoving(true);
    try {
      await api.uninstall(target.id, target.id === "modrinth" ? settings.modrinthProfile : null);
      setConfirm(false);
      onUninstalled();
    } catch (e) {
      setError(asLauncherError(e));
    } finally {
      setRemoving(false);
    }
  };

  return (
    <section className="page page-settings" aria-labelledby="settings-title">
      <h1 id="settings-title">Settings</h1>

      <div className="settings-grid">
        <div className="group">
          <h2>Launchers</h2>
          <ul className="paths">
            {targets.map((t) => (
              <li key={t.id} className={`path${t.found ? "" : " is-missing"}`}>
                <span className="path-text">
                  <strong>
                    {t.name}
                    {t.experimental ? <span className="tag">Experimental</span> : null}
                  </strong>
                  <span>{t.found ? (t.modsDir ?? (t.profiles.length ? profileCount(t.profiles) : "Found")) : "Not installed on this PC"}</span>
                </span>
                {t.found && t.modsDir ? (
                  <button type="button" className="icon-btn" aria-label={`Open the ${t.name} mods folder`} onClick={() => api.openPath(t.modsDir!)}>
                    <FolderIcon size={18} />
                  </button>
                ) : null}
              </li>
            ))}
          </ul>

          <h2 className="group-gap">This launcher</h2>
          <div className="setting">
            <span className="setting-text">
              <strong>KOTH Launcher {info?.version ?? ""}</strong>
              <span>{selfUpdateNote ?? "Updates itself from the same GitHub releases."}</span>
            </span>
            <button type="button" className="ghost-btn" disabled={busy} onClick={onSelfUpdateCheck}>
              Check now
            </button>
          </div>

          {target?.installed ? (
            <div className="setting danger">
              <span className="setting-text">
                <strong>Remove KOTH from {target.name}</strong>
                <span>
                  {busy
                    ? "Wait for the install to finish."
                    : confirm
                      ? "This deletes the KOTH files it installed. Your profile stays."
                      : `Installed: ${target.installed.version}`}
                </span>
              </span>
              {confirm ? (
                <span className="confirm">
                  <button type="button" className="ghost-btn" onClick={() => setConfirm(false)}>
                    Keep
                  </button>
                  <button type="button" className="danger-btn" disabled={removing || busy} onClick={uninstall}>
                    {removing ? "Removing…" : "Remove"}
                  </button>
                </span>
              ) : (
                <button type="button" className="ghost-btn" disabled={busy} onClick={() => setConfirm(true)}>
                  Remove…
                </button>
              )}
            </div>
          ) : null}
          {error ? <p className="inline-error">{error.message}</p> : null}

        </div>

        <div className="group">
          <h2>Behavior</h2>
          <Switch
            label="Go to the tray on Play"
            hint="Keeps checking for updates while you play."
            checked={settings.minimizeOnPlay}
            onChange={(v) => set({ minimizeOnPlay: v })}
          />
          <Switch label="Start with Windows" hint="Opens in the tray when you sign in." checked={settings.autostart} onChange={(v) => set({ autostart: v })} />
          <label className="setting">
            <span className="setting-text">
              <strong>Check for updates</strong>
              <span>How often the tray checks GitHub.</span>
            </span>
            <select className="select" value={settings.checkIntervalMin} onChange={(e) => set({ checkIntervalMin: Number(e.target.value) })}>
              <option value={15}>Every 15 min</option>
              <option value={30}>Every 30 min</option>
              <option value={60}>Every hour</option>
            </select>
          </label>

          <h2 className="group-gap">Theme</h2>
          <div className="theme-cards" role="radiogroup" aria-label="Theme">
            {THEMES.map((t) => (
              <button key={t.id} type="button" role="radio" aria-checked={t.id === theme} className="theme-card" onClick={() => onTheme(t.id)}>
                <span className="theme-card-img" style={{ backgroundImage: `url(${t.thumb})` }} />
                <strong>{t.name}</strong>
                <span>{t.place}</span>
              </button>
            ))}
          </div>
          <p className="credit">Photo: {themeById(theme).credit}. CC BY 4.0.</p>

          <h2 className="group-gap">Color</h2>
          <div className="swatches" role="radiogroup" aria-label="Color">
            {ACCENTS.map((a) => (
              <button
                key={a.id}
                type="button"
                role="radio"
                aria-checked={a.id === accent}
                aria-label={a.name}
                title={a.name}
                className={`swatch${a.hex ? "" : " swatch-auto"}`}
                style={a.hex ? { background: a.hex } : { backgroundImage: `url(${themeById(theme).thumb})` }}
                onClick={() => onAccent(a.id)}
              />
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
