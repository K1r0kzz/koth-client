import { Chapter } from "./Chapter";
import { Copy } from "./Copy";
import { Flight } from "./Flight";
import { Hud } from "./Hud";
import { Menu } from "./Menu";
import { Outfit } from "./Outfit";
import { Skies } from "./Skies";
import { World } from "./World";
import { CLIENT, DASHBOARD, DISCORD, LAUNCHER, RELEASES, SOURCE } from "../lib/release";

function Mark() {
  return (
    <svg viewBox="52 54 152 148" aria-hidden="true"><path fill="currentColor" d="M57 58.3H71V69.8H80.5V58.3H94.6V69.8H104.1V58.3H118V80.4L106.2 91.4V124L150 75H198.1L138.8 140.2L190.8 198.3H141.6L106.2 156V198.3H68.1V91L57 80.4Z" /></svg>
  );
}

export default function Home() {
  return (
    <>
      <World />
      <header className="nav">
        <a href="#top" className="brand"><Mark /><span>KOTH Client</span></a>
        <nav aria-label="Sections">
          <a href="#modules">Modules</a>
          <a href="#crystal">Combat</a>
          <a href="#hud">HUD</a>
          <a href="#skies">Skies</a>
          <a href="#install">Install</a>
        </nav>
        <a href={DISCORD} className="nav-out">Discord</a>
      </header>

      <main id="top">
        <section className="hero" data-scene="morning" aria-labelledby="hero-title">
          <h1 id="hero-title">Hold the hill.</h1>
          <p>KOTH is a free PvP and visuals client for Minecraft 1.21.11. More than 300 modules, and one window to run them all.</p>
          <div className="actions">
            <a className="btn" href={LAUNCHER.url}>Get the launcher <span>for Windows</span></a>
            <a className="btn quiet" href="#install">Install by hand</a>
          </div>
        </section>

        <section id="modules" className="pin long" data-scene="noon" aria-labelledby="modules-title"><Menu /></section>
        <section className="pin flight" data-scene="flight" aria-labelledby="flight-title"><Flight /></section>
        <Chapter scene="crystal" title="Crystals on one key.">
          <p>Auto Hit Crystal does the obsidian, the crystal and the explosion from a single key. Tap for one, hold to keep going.</p>
        </Chapter>
        <Chapter scene="totem" title="Popped? Next one." right>
          <p>Auto Totem puts a new totem in your hand when the last one pops. Totem Counter keeps the number on your screen.</p>
        </Chapter>
        <Chapter scene="mace" title="Fall, swap, slam.">
          <p>Auto Mace picks Density or Breach for the hit and handles the stun slam. Mace Prediction draws the path your opponent is falling or flying along.</p>
        </Chapter>
        <Chapter scene="player" title="Dress for the top." right>
          <p>Cosmetics sit on your own skin, each with its own colours and size. The emote wheel has 90 dances for when you win.</p>
          <Outfit />
        </Chapter>

        <section id="hud" className="pin" data-scene="golden" aria-labelledby="hud-title"><Hud /></section>
        <Chapter scene="donut" title="Yes, there’s a donut.">
          <p>DonutSMP has its own category: chunk finders, a region map, auto sell, a staff list and more, made for that one server.</p>
        </Chapter>
        <section id="skies" className="pin" data-scene="night" aria-labelledby="skies-title"><Skies /></section>

        <Chapter scene="launcher" title="One click to play." right>
          <p>KOTH Launcher finds the launcher you already use, sets up Fabric and a KOTH profile in it, and updates both for you.</p>
          <div className="actions"><a className="btn" href={LAUNCHER.url}>Get the launcher <span>{LAUNCHER.size}</span></a></div>
        </Chapter>

        <section id="install" className="install" data-scene="dawn" aria-labelledby="install-title">
          <div className="install-box" data-solid>
            <h2 id="install-title">Take the hill.</h2>
            <p>The launcher sets up Fabric 1.21.11 and a KOTH profile in the launcher you already use, then keeps both up to date. It works with the Minecraft Launcher, Prism and Modrinth.</p>
            <div className="actions">
              <a className="btn" href={LAUNCHER.url}>Download for Windows <span>{LAUNCHER.size}</span></a>
            </div>
            <ul className="files" aria-label="All downloads">
              <li><a href={CLIENT.url}>PvP jar</a><span>{CLIENT.name}, {CLIENT.size}</span></li>
              <li><a href={DASHBOARD.url}>Dashboard jar</a><span>{CLIENT.name}, {DASHBOARD.size}</span></li>
              <li><a href={SOURCE.url}>Source code</a><span>Client and launcher, on GitHub</span></li>
              <li><a href={SOURCE.zip}>Source as a zip</a><span>{CLIENT.name}</span></li>
              <li><a href={RELEASES}>All releases</a><span>Older builds and release notes</span></li>
            </ul>
            <details>
              <summary>Install by hand</summary>
              <ol>
                <li>Install <a href="https://fabricmc.net/use/">Fabric Loader</a> 0.19.5 or newer for Minecraft 1.21.11. You need Java 21.</li>
                <li>Put <a href="https://modrinth.com/mod/fabric-api">Fabric API</a> in your mods folder.</li>
                <li>Put <a href={CLIENT.url}>the KOTH jar</a> ({CLIENT.name}, {CLIENT.size}) next to it. Keep only one KOTH jar there.</li>
                <li>Start the game and press Right Shift.</li>
              </ol>
              <p>SHA-256 of {CLIENT.file}</p>
              <Copy value={CLIENT.sha256} />
            </details>
            <details>
              <summary>Can I get banned for using it?</summary>
              <p>Yes. Many servers ban players who use combat modules. Check the rules where you play.</p>
            </details>
            <details>
              <summary>Does it run on a Mac or a phone?</summary>
              <p>KOTH is built and tested on Windows. Mac and mobile launchers are not supported yet.</p>
            </details>
            <details>
              <summary>Where do I report a bug?</summary>
              <p>In the <a href={DISCORD}>Discord</a>. KOTH is in beta, so expect some, and frequent builds.</p>
            </details>
          </div>
        </section>
      </main>

      <footer data-solid>
        <Mark />
        <p>KOTH Client is not affiliated with Mojang, Microsoft or DonutSMP. Minecraft is a trademark of Mojang Synergies AB. Space photograph in the launcher: NASA, ESA, CSA, STScI.</p>
        <nav aria-label="Links"><a href={DISCORD}>Discord</a><a href={SOURCE.url}>Source code</a><a href={RELEASES}>All releases</a></nav>
      </footer>
    </>
  );
}
