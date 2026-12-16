import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { getCurrentWindow } from "@tauri-apps/api/window";
import {
  api,
  asLauncherError,
  inTauri,
  onProgress,
  onTrayPlay,
  onUpdateAvailable,
  type LauncherError,
  type Progress,
  type Release,
  type Settings,
  type Target,
  type TargetId,
} from "./api";
import { Action, overall, type ActionMode } from "./Action";
import type { HillState } from "./hillRenderer";
import { AlertIcon, ChevronIcon, CloseIcon, GearIcon, HomeIcon, LauncherIcon, Mark, MemoryIcon, MinimizeIcon, NotesIcon } from "./Icons";
import { NotesPage } from "./NotesPage";
import { PillSelect, type PillOption } from "./PillSelect";
import { ReleasePanel } from "./ReleasePanel";
import { SettingsPage } from "./SettingsPage";
import { Backdrop } from "./Backdrop";
import { isCompatibleProfile, loaderName, played, versionName } from "./format";
import { THEMES, accentDust, accentRgb, accentVars, loadAccent, loadTheme, saveAccent, saveTheme, themeById, type AccentId, type ThemeId } from "./themes";

type Page = "home" | "notes" | "settings";

const MEMORY = [2048, 3072, 4096, 6144, 8192];

type ShownError = { error: LauncherError; where: string; action: "install" | "update" | "play" | "other" };

function errorCopy({ error: e, where, action }: ShownError) {
  switch (e.kind) {
    case "GameRunning":
      return `Minecraft is still running. Close it, then press ${action === "install" ? "Install" : "Update"} again.`;
    case "Signature":
      return "This release failed its signature check, so nothing was installed. Tell us in the Discord.";
    case "Network":
      return "GitHub can't be reached. Check your connection and try again.";
    case "NotFound":
      return `${where} wasn't found where it should be. Reinstall it or pick another launcher.`;
    case "Launcher":
      return `${where} didn't start: ${e.message}`;
    default:
      return e.message;
  }
}

export function App() {
  const [page, setPage] = useState<Page>("home");
  const [theme, setThemeState] = useState<ThemeId>(loadTheme);
  const setTheme = useCallback((id: ThemeId) => {
    setThemeState(id);
    saveTheme(id);
  }, []);
  const [accent, setAccentState] = useState<AccentId>(loadAccent);
  const setAccent = useCallback((id: AccentId) => {
    setAccentState(id);
    saveAccent(id);
  }, []);
  const [settings, setSettings] = useState<Settings | null>(null);
  const [targets, setTargets] = useState<Target[] | null>(null);
  const [baseError, setBaseError] = useState<LauncherError | null>(null);
  const [release, setRelease] = useState<Release | null>(null);
  const [releaseError, setReleaseError] = useState<LauncherError | null>(null);
  const [releaseChecking, setReleaseChecking] = useState(true);
  const [progress, setProgress] = useState<Progress | null>(null);
  const [starting, setStarting] = useState(false);
  const [shown, setShown] = useState<ShownError | null>(null);
  const [playHint, setPlayHint] = useState<string | null>(null);
  // The release card: shut until the player opens it, except that a new update opens it once.
  const [cardOpen, setCardOpen] = useState(false);
  const announced = useRef<string | null>(null);
  const [selfUpdate, setSelfUpdate] = useState<{ version: string; install: (onChunk: (pct: number | null) => void) => Promise<void> } | null>(null);
  const [selfUpdating, setSelfUpdating] = useState<{ pct: number | null; error: string | null } | null>(null);
  const [selfUpdateNote, setSelfUpdateNote] = useState<string | null>(null);
  const installing = useRef(false);
  const trayRef = useRef<() => void>(() => {});

  const refreshTargets = useCallback(
    () =>
      api.detectTargets().then(
        (t) => {
          setTargets(t);
          return t;
        },
        (e) => {
          setBaseError(asLauncherError(e));
          return null;
        },
      ),
    [],
  );

  const loadBase = useCallback(() => {
    setBaseError(null);
    api.getSettings().then(setSettings, (e) => setBaseError(asLauncherError(e)));
    refreshTargets();
  }, [refreshTargets]);

  const loadRelease = useCallback(async (force: boolean) => {
    setReleaseChecking(true);
    try {
      setRelease(await api.fetchManifest(force));
      setReleaseError(null);
    } catch (e) {
      setReleaseError(asLauncherError(e));
    } finally {
      setReleaseChecking(false);
    }
  }, []);

  const checkSelfUpdate = useCallback(async (manual: boolean) => {
    if (!inTauri) {
      if (manual) setSelfUpdateNote("You're on the latest launcher.");
      return;
    }
    try {
      const { check } = await import("@tauri-apps/plugin-updater");
      const update = await check();
      if (update) {
        setSelfUpdate({
          version: update.version,
          install: async (onChunk) => {
            let total = 0;
            let got = 0;
            await update.downloadAndInstall((ev) => {
              if (ev.event === "Started") total = ev.data.contentLength ?? 0;
              else if (ev.event === "Progress") {
                got += ev.data.chunkLength;
                onChunk(total ? Math.min(99, Math.round((got / total) * 100)) : null);
              }
            });
            const { relaunch } = await import("@tauri-apps/plugin-process");
            await relaunch();
          },
        });
        setSelfUpdateNote(`Launcher ${update.version} is ready.`);
      } else if (manual) setSelfUpdateNote("You're on the latest launcher.");
    } catch {
      if (manual) setSelfUpdateNote("Couldn't check for launcher updates right now.");
    }
  }, []);

  useEffect(() => {
    loadBase();
    loadRelease(false);
    checkSelfUpdate(false);
    const subs = [
      onProgress((p) => {
        // Events and the command result travel separate IPC paths: a late event after
        // the install settled must not reopen the pipeline.
        if (installing.current) setProgress(p);
      }),
      onUpdateAvailable((r) => {
        setRelease(r);
        setReleaseError(null);
        refreshTargets();
      }),
      onTrayPlay(() => trayRef.current()),
    ];
    // Started by Windows sign-in with --hidden: stay in the tray until the player opens it.
    if (inTauri)
      api.appInfo().then(
        (i) => !i.startHidden && requestAnimationFrame(() => getCurrentWindow().show().catch(() => {})),
        () => getCurrentWindow().show().catch(() => {}),
      );
    return () => {
      subs.forEach((p) => p.then((un) => un()));
    };
  }, [loadBase, loadRelease, checkSelfUpdate, refreshTargets]);

  const target = useMemo(() => targets?.find((t) => t.id === settings?.target) ?? null, [targets, settings]);
  const savedProfile = target?.id === "modrinth" ? (settings?.modrinthProfile ?? null) : null;
  // A saved Modrinth profile that was deleted, renamed or is not Fabric 1.21.11 counts as no choice.
  const profile =
    savedProfile && target?.profiles.some((p) => p.id === savedProfile && isCompatibleProfile(p)) ? savedProfile : null;
  const installed = target?.installed?.version ?? null;
  const where = target?.name ?? "your launcher";
  const offline = release?.fromCache === true || (!release && releaseError?.kind === "Network");
  const busy = progress !== null;

  const mode: ActionMode =
    !settings || targets === null
      ? "checking"
      : starting
        ? "starting"
        : !target
          ? "choose"
          : target.id === "modrinth" && !profile
            ? "choose-profile"
            : !installed
              ? !release && releaseChecking
                ? "checking"
                : "install"
              : release && installed !== release.version
                ? "update"
                : "play";

  const saveSettings = useCallback(
    async (next: Settings) => {
      const prev = settings;
      setSettings(next);
      try {
        setSettings(await api.saveSettings(next));
      } catch (e) {
        setShown({ error: asLauncherError(e), where, action: "other" });
        return;
      }
      if (prev && (prev.target !== next.target || prev.modrinthProfile !== next.modrinthProfile)) {
        setShown(null);
        setPlayHint(null);
        refreshTargets();
      }
    },
    [settings, where, refreshTargets],
  );

  const play = useCallback(async () => {
    if (!target || starting) return;
    setShown(null);
    setPlayHint(null);
    setStarting(true);
    try {
      setPlayHint(await api.play(target.id, profile));
    } catch (e) {
      setShown({ error: asLauncherError(e), where, action: "play" });
    } finally {
      setTimeout(() => setStarting(false), 2400);
    }
  }, [target, profile, where, starting]);

  const install = useCallback(async (): Promise<boolean> => {
    if (!target || installing.current) return false;
    const action = installed ? "update" : "install";
    installing.current = true;
    setShown(null);
    setProgress({ stage: "resolve", file: null, done: 0, total: 0 });
    try {
      await api.install(target.id, profile);
      setProgress({ stage: "done", file: null, done: 1, total: 1 });
      await refreshTargets();
      await new Promise((r) => setTimeout(r, 1100));
      return true;
    } catch (e) {
      setShown({ error: asLauncherError(e), where, action });
      return false;
    } finally {
      installing.current = false;
      setProgress(null);
    }
  }, [target, profile, installed, where, refreshTargets]);

  // Play from the tray follows the same rules as the primary button: an update runs
  // first, and nothing launches while checking, installing or starting.
  trayRef.current = () => {
    if (installing.current || starting) return;
    if (mode === "play") play();
    else if (mode === "update") install().then((ok) => { if (ok) play(); });
    else if (inTauri) {
      const w = getCurrentWindow();
      w.show().then(() => w.setFocus()).catch(() => {});
    }
  };

  const actions = useRef<HTMLDivElement>(null);
  const onAct = () => {
    if (mode === "install" || mode === "update") install();
    else if (mode === "play") play();
    else if (mode === "choose" || mode === "choose-profile")
      actions.current?.querySelectorAll<HTMLButtonElement>(".pill-select .pill")[mode === "choose" ? 0 : 1]?.click();
  };

  const runSelfUpdate = async () => {
    if (!selfUpdate || selfUpdating || busy) return;
    setSelfUpdating({ pct: null, error: null });
    try {
      await selfUpdate.install((pct) => setSelfUpdating({ pct, error: null }));
    } catch (e) {
      setSelfUpdating({ pct: null, error: asLauncherError(e).message || "The download failed." });
    }
  };

  const allTargets = targets ?? [];
  const targetOptions: PillOption<TargetId>[] = allTargets.map((t) => ({
    value: t.id,
    label: t.name,
    disabled: !t.found,
    hint: !t.found ? "Not installed" : t.experimental ? "Experimental" : t.installed ? `KOTH ${versionName(t.installed.version)}` : "No KOTH yet",
    dot: !t.found ? "none" : t.installed ? (release && t.installed.version !== release.version ? "update" : "current") : "none",
  }));
  const found = allTargets.filter((t) => t.found).length;

  // Profiles that can run KOTH come first, most recently played on top; the rest stay
  // visible (so the player sees why theirs is missing) but can't be picked.
  const profiles = target?.id === "modrinth" ? target.profiles : [];
  const ready = profiles
    .filter(isCompatibleProfile)
    .sort((a, b) => (b.lastPlayed ?? 0) - (a.lastPlayed ?? 0) || a.name.localeCompare(b.name));
  const other = profiles.filter((p) => !isCompatibleProfile(p)).sort((a, b) => a.name.localeCompare(b.name));
  const profileOptions: PillOption<string>[] = [
    ...ready.map((p) => ({
      value: p.id,
      label: p.name,
      group: "Ready for KOTH",
      hint: p.lastPlayed ? played(p.lastPlayed) : "Never played",
    })),
    ...other.map((p) => ({
      value: p.id,
      label: p.name,
      group: "Needs Fabric 1.21.11",
      disabled: true,
      hint: p.gameVersion ? `${loaderName(p.loader)} ${p.gameVersion}` : "Version unknown",
    })),
  ];

  const status = ((): { dot: string; title: string; text: string } => {
    if (baseError && (!settings || targets === null))
      return { dot: "none", title: "Launchers not found", text: "Couldn't read your launchers." };
    if (!settings || targets === null) return { dot: "none", title: "Getting ready", text: "Looking for your launchers…" };
    if (progress && release && progress.stage !== "done")
      return { dot: "none", title: installed ? "Updating KOTH" : "Installing KOTH", text: `KOTH ${versionName(release.version)} for ${where}` };
    if (!target)
      return { dot: "none", title: "Pick your launcher", text: `${found} launcher${found === 1 ? "" : "s"} found on this PC.` };
    if (target.id === "modrinth" && !profile)
      return {
        dot: "none",
        title: "Pick a profile",
        text: ready.length
          ? `${ready.length} Modrinth profile${ready.length === 1 ? "" : "s"} can run KOTH.`
          : "No Modrinth profile runs Fabric 1.21.11 yet. Create one in Modrinth, then come back.",
      };
    if (!installed)
      return {
        dot: "none",
        title: "Ready to install",
        text: release ? `KOTH ${versionName(release.version)} for ${where}.` : releaseChecking ? "Checking GitHub for the latest release…" : `KOTH isn't in ${where} yet.`,
      };
    if (release && installed !== release.version)
      return { dot: "update", title: "Update ready", text: `${versionName(installed)} to ${versionName(release.version)} for ${where}` };
    if (releaseChecking && !release)
      return { dot: "current", title: "Ready to play", text: `KOTH ${versionName(installed)} in ${where}. Checking for updates…` };
    if (offline) return { dot: "current", title: "Ready to play", text: `KOTH ${versionName(installed)} in ${where}. Offline, so updates can't be checked.` };
    return { dot: "current", title: "Ready to play", text: `KOTH ${versionName(installed)} in ${where}, up to date.` };
  })();

  const updateTo = mode === "update" && release ? release.version : null;
  useEffect(() => {
    if (!updateTo || announced.current === updateTo) return;
    announced.current = updateTo;
    setCardOpen(true);
  }, [updateTo]);

  // The hill tells the same story as the button: lanterns climb with the install, the beam
  // stands when KOTH can be played, and Play flies into the crown.
  const climbed = progress ? overall(progress) : mode === "play" || mode === "starting" || mode === "update" ? 1 : 0.1;
  const beam = progress ? (progress.stage === "done" ? 1 : 0) : mode === "starting" ? 1.5 : mode === "play" ? 1 : mode === "update" ? 0.3 : 0;
  const shot: HillState["shot"] = page !== "home" ? "side" : mode === "starting" ? "launch" : "home";
  const hill = useMemo<HillState>(
    () => ({ lit: climbed, beam, shot, theme, accent: accentRgb(accent, themeById(theme)) }),
    [climbed, beam, shot, theme, accent],
  );

  const win = inTauri ? getCurrentWindow() : null;

  return (
    <div className={`app page-${page}${mode === "starting" ? " is-launching" : ""}`} data-theme={theme} style={accentVars(accent)}>
      <Backdrop theme={themeById(theme)} dust={accentDust(accent, themeById(theme))} hill={hill}>
        {page === "home" ? (
          <p className="masthead">
            {"KOTH".split("").map((c, i) => (
              <span key={i} style={{ "--i": i } as React.CSSProperties}>
                {c}
              </span>
            ))}
          </p>
        ) : null}
      </Backdrop>
      <div className="scrim" aria-hidden="true" />

      <header className="topbar" data-tauri-drag-region>
        <div className="brand" data-tauri-drag-region>
          <Mark size={30} />
          <span className="brand-text" data-tauri-drag-region>
            KOTH<small>client</small>
          </span>
        </div>

        <nav className="nav" aria-label="Pages">
          {(
            [
              ["home", "Home", <HomeIcon key="h" />],
              ["notes", "Release notes", <NotesIcon key="n" />],
              ["settings", "Settings", <GearIcon key="s" />],
            ] as const
          ).map(([id, label, icon]) => (
            <button key={id} type="button" className="nav-item" aria-current={page === id ? "page" : undefined} onClick={() => setPage(id)}>
              {icon}
              <span>{label}</span>
            </button>
          ))}
        </nav>

        <div className="topbar-end">
          <div className="scene-picker" role="radiogroup" aria-label="Theme">
            {THEMES.map((t) => (
              <button
                key={t.id}
                type="button"
                role="radio"
                aria-checked={t.id === theme}
                aria-label={t.name}
                title={t.name}
                className="scene-pick"
                style={{ backgroundImage: `url(${t.thumb})` }}
                onClick={() => setTheme(t.id)}
              />
            ))}
          </div>
        <div className="winctl">
          <button type="button" aria-label="Minimize" onClick={() => win?.minimize()}>
            <MinimizeIcon size={16} />
          </button>
          <button type="button" aria-label="Close to the tray" title="Close to the tray" className="winctl-close" onClick={() => win?.hide()}>
            <CloseIcon size={16} />
          </button>
        </div>
        </div>
      </header>

      {selfUpdate ? (
        <div className="toast glass" role="status">
          <span>
            {selfUpdating?.error
              ? `Launcher update failed: ${selfUpdating.error}`
              : selfUpdating
                ? `Downloading launcher ${selfUpdate.version}${selfUpdating.pct !== null ? ` · ${selfUpdating.pct}%` : "…"}`
                : `Launcher ${selfUpdate.version} is ready.`}
          </span>
          {!selfUpdating || selfUpdating.error ? (
            <button type="button" className="text-btn" disabled={busy} onClick={runSelfUpdate}>
              {selfUpdating?.error ? "Try again" : "Restart to update"}
            </button>
          ) : null}
        </div>
      ) : null}

      <main className="view" key={page}>
        {page === "home" ? (
          <div className="home">
            <div className="hero">
              <h1 className="sr-only">KOTH Client</h1>
              <h2 className="state">{status.title}</h2>
              <p className="status">
                {status.dot !== "none" ? <i className={`dot dot-${status.dot}`} aria-hidden="true" /> : null}
                {status.text}
              </p>
              {baseError && (!settings || targets === null) ? (
                <p className="inline-error" role="alert">
                  <AlertIcon size={16} />
                  {baseError.message}
                  <button type="button" className="text-btn" onClick={loadBase}>
                    Try again
                  </button>
                </p>
              ) : shown ? (
                <p className="inline-error" role="alert">
                  <AlertIcon size={16} />
                  {errorCopy(shown)}
                </p>
              ) : playHint ? (
                <p className="inline-note" role="status">
                  {playHint}
                </p>
              ) : target?.id === "official" && mode === "play" ? (
                <p className="inline-note">Minecraft Launcher opens on the KOTH Client profile; press Play there to start the game.</p>
              ) : target?.experimental ? (
                <p className="inline-note">Lunar support is experimental: Lunar&rsquo;s own Fabric loader decides whether KOTH loads.</p>
              ) : null}
            </div>

            <div className="actions dock" ref={actions}>
              <div className="pills">
              <PillSelect
                label="Launcher"
                icon={<LauncherIcon size={18} />}
                value={settings?.target ?? null}
                options={targetOptions}
                placeholder="Choose"
                badge={target ? undefined : `${found} found`}
                onChange={(v) => settings && saveSettings({ ...settings, target: v })}
                disabled={!settings || targets === null || busy}
              />
              {target?.id === "modrinth" ? (
                <PillSelect
                  label="Profile"
                  icon={<LauncherIcon size={18} />}
                  value={profile}
                  options={profileOptions}
                  placeholder="Choose"
                  onChange={(v) => settings && saveSettings({ ...settings, modrinthProfile: v })}
                  disabled={busy}
                />
              ) : target && (target.id === "official" || target.id === "prism") ? (
                <PillSelect
                  label="Memory"
                  icon={<MemoryIcon size={18} />}
                  value={String(settings?.memoryMb ?? 4096)}
                  options={MEMORY.map((m) => ({ value: String(m), label: `${m / 1024} GB` }))}
                  placeholder="4 GB"
                  onChange={(v) => settings && saveSettings({ ...settings, memoryMb: Number(v) })}
                  disabled={busy}
                />
              ) : null}
              </div>
              <Action mode={mode} version={release?.version ?? null} where={where} progress={progress} onAct={onAct} />
              <button
                type="button"
                className="release-toggle"
                aria-expanded={cardOpen}
                aria-controls="release-card"
                onClick={() => setCardOpen((o) => !o)}
              >
                <span className="release-toggle-label">{mode === "update" ? "New version" : "What\u2019s new"}</span>
                <span className="release-toggle-ver">{release ? versionName(release.version) : releaseChecking ? "Checking\u2026" : "Offline"}</span>
                <ChevronIcon size={16} />
              </button>
            </div>

            {cardOpen ? (
              <ReleasePanel
                release={release}
                offline={offline}
                onRetry={() => loadRelease(true)}
                onAllNotes={() => setPage("notes")}
                onClose={() => setCardOpen(false)}
              />
            ) : null}
          </div>
        ) : page === "notes" ? (
          <NotesPage current={installed} />
        ) : settings && targets ? (
          <SettingsPage
            settings={settings}
            targets={targets}
            busy={busy}
            onSettings={saveSettings}
            onSelfUpdateCheck={() => checkSelfUpdate(true)}
            selfUpdateNote={selfUpdateNote}
            onUninstalled={refreshTargets}
            theme={theme}
            onTheme={setTheme}
            accent={accent}
            onAccent={setAccent}
          />
        ) : (
          <section className="page">
            <h1>Settings</h1>
            <div className="page-empty">
              <p>{baseError ? `Couldn't read your settings: ${baseError.message}` : "Loading…"}</p>
              {baseError ? (
                <button type="button" className="text-btn" onClick={loadBase}>
                  Try again
                </button>
              ) : null}
            </div>
          </section>
        )}
      </main>
    </div>
  );
}
