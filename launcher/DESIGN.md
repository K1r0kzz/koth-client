---
name: KOTH Client
description: Landing site for a free Fabric PvP and visuals client for Minecraft 1.21.11, dressed in the client's own liquid-glass look.
colors:
  ground: "#0f0a12"
  panel-solid: "#1b141f"
  panel: "rgba(30, 22, 34, 0.66)"
  line: "rgba(255, 236, 250, 0.1)"
  line-strong: "rgba(255, 236, 250, 0.2)"
  text: "#f4ecf3"
  muted: "#b9a8b8"
  faint: "#8d7c8c"
  mauve: "#d6a4cc"
  mauve-deep: "#c58cba"
  on-mauve: "#1c1019"
  online: "#5fdc8c"
  ember: "#f2922f"
typography:
  display:
    fontFamily: "Sora, system-ui, sans-serif"
    fontSize: "clamp(44px, 7.2vw, 96px)"
    fontWeight: 700
    lineHeight: 0.95
    letterSpacing: "-0.04em"
  headline:
    fontFamily: "Sora, system-ui, sans-serif"
    fontSize: "clamp(32px, 4.4vw, 60px)"
    fontWeight: 600
    lineHeight: 1.02
    letterSpacing: "-0.035em"
  title:
    fontFamily: "Sora, system-ui, sans-serif"
    fontSize: "20px"
    fontWeight: 600
    letterSpacing: "-0.02em"
  body:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "16px"
    fontWeight: 400
    lineHeight: 1.55
  body-lead:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "17px"
    fontWeight: 400
    lineHeight: 1.55
  ui:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "15.5px"
    fontWeight: 600
  label:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "12.5px"
    fontWeight: 600
    letterSpacing: "0.08em"
  wordmark:
    fontFamily: "Sora, system-ui, sans-serif"
    fontSize: "17px"
    fontWeight: 700
    lineHeight: 1
    letterSpacing: "0.22em"
  mono:
    fontFamily: "ui-monospace, Cascadia Code, SF Mono, Consolas, monospace"
    fontSize: "13px"
rounded:
  badge: "7px"
  chip: "9px"
  sm: "10px"
  field: "12px"
  button: "14px"
  md: "16px"
  nav: "18px"
  lg: "24px"
  pill: "99px"
spacing:
  2xs: "6px"
  xs: "10px"
  sm: "12px"
  md: "20px"
  lg: "24px"
  xl: "64px"
  gutter: "clamp(20px, 5vw, 72px)"
  band: "clamp(96px, 14vh, 168px)"
  max: "1320px"
components:
  button-primary:
    backgroundColor: "{colors.mauve-deep}"
    textColor: "{colors.on-mauve}"
    typography: "{typography.ui}"
    rounded: "{rounded.button}"
    padding: "0 22px"
    height: "52px"
  button-glass:
    backgroundColor: "rgba(24, 17, 27, 0.55)"
    textColor: "{colors.text}"
    typography: "{typography.ui}"
    rounded: "{rounded.button}"
    padding: "0 22px"
    height: "52px"
  button-glass-hover:
    backgroundColor: "rgba(40, 29, 44, 0.7)"
  nav-link:
    textColor: "{colors.muted}"
    rounded: "{rounded.sm}"
    padding: "8px 12px"
  nav-link-hover:
    backgroundColor: "rgba(255, 236, 250, 0.06)"
    textColor: "{colors.text}"
  chip:
    textColor: "{colors.muted}"
    rounded: "{rounded.chip}"
    padding: "6px 12px"
  chip-selected:
    backgroundColor: "{colors.mauve}"
    textColor: "{colors.on-mauve}"
  search-field:
    backgroundColor: "rgba(255, 236, 250, 0.04)"
    textColor: "{colors.text}"
    rounded: "{rounded.field}"
    padding: "0 14px"
    height: "50px"
  glass-panel:
    backgroundColor: "{colors.panel}"
    rounded: "{rounded.lg}"
  capture-frame:
    backgroundColor: "{colors.panel-solid}"
    rounded: "{rounded.lg}"
  pin:
    backgroundColor: "{colors.mauve}"
    textColor: "{colors.on-mauve}"
    rounded: "{rounded.pill}"
    size: "30px"
  compare-tag:
    backgroundColor: "rgba(16, 10, 18, 0.8)"
    textColor: "#ffffff"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "6px 12px"
  module-badge:
    backgroundColor: "rgba(214, 164, 204, 0.12)"
    textColor: "#e7c6df"
    rounded: "{rounded.badge}"
    padding: "3px 8px"
---

# Design System: KOTH Client

## Overview

**Creative North Star: "The Game Behind Glass"**

The site wears the client's own skin. Everything sits on a plum-black night sky (a seeded canvas star field over a slowly drifting nebula, both fixed behind the page) and every surface is the client's liquid glass: translucent plum panels, 1px light borders, generous 10-24px radii, soft deep shadows. The real in-game captures are the content; the site's job is to frame them, point at them, and get out of the way. Mauve, the colour of the title screen's Multiplayer button, is the single voice for action.

Density is low and cinematic. The first viewport is a full-bleed 100svh compare stage (vanilla left, KOTH right, a glass handle between them); scrolling settles that stage into a framed, rounded window, then the page proceeds in wide bands, each a large tight Sora headline beside a muted lead paragraph, followed by one capture or one working tool. Features are explained by numbered pins on the real capture and a matching legend, never by icon cards.

Motion is one orchestrated entrance, one authored handle sweep, scroll-linked framing, and blur-to-sharp reveals; with reduced motion everything is static and settled. A code-only capture mode (the `NEXT_PUBLIC_CAPTURE` build adds a `.capture` class to `<html>` that disables every animation and transition and loads images eagerly) exists for review screenshots only; it is a review tool, not part of the design.

**Key Characteristics:**
- Plum-black night ground with a live star field and drifting nebula behind everything.
- Liquid-glass surfaces: translucent plum fill, backdrop blur, 1px light border, 10-24px radii.
- One accent: mauve for the primary action, pins, selected chips, focus and the second headline line.
- Real captures as proof, annotated with numbered mauve pins and a numbered legend.
- Sora set large and tight for headlines; Inter for everything the client itself would say.

## Colors

A near-monochrome plum night with one warm-pink voice (mauve) and two functional signals (online green, ember orange).

### Primary
- **Multiplayer Mauve** (mauve): the primary accent. The second headline line, pins and legend counters, the selected chip, focus outlines, search focus, caret, link buttons, the main install step's numeral.
- **Deep Mauve** (mauve-deep): the bottom stop of the primary button's vertical gradient (top stop `#e2b6d9`) and the hue of its coloured glow.
- **Mauve Ink** (on-mauve): text and icons on any mauve fill.

### Tertiary
- **Ember** (ember): reserved for the HUD band, where it echoes the capture's ember sky: a faint radial glow behind the band, the HUD frame's border tint, and the glow around each relit widget. Used only as low-alpha light, never as a fill or text colour.
- **Online Green** (online): the status dot beside the version line, with a 3px translucent ring. Signal only.

### Neutral
- **Night Plum** (ground): page ground, theme colour, scrollbar track.
- **Panel Plum** (panel-solid): opaque fill behind captures while they load.
- **Glass Plum** (panel): translucent fill of glass panels such as the install steps; always paired with backdrop blur.
- **Hairline** (line) and **Strong Hairline** (line-strong): the 1px light borders that define every glass edge and divider. Strong for outer panel edges, buttons, chips and fields; regular for inner dividers and legend rules.
- **Petal White** (text): primary text. Headlines in the hero are pure white.
- **Dusk Muted** (muted): lead paragraphs, legend notes, nav links at rest, chip text.
- **Faint Mauve-Grey** (faint): counts, hints, placeholders, legal line. Small supporting text only.

### Named Rules
**The One Voice Rule.** Mauve is the only accent that means "act" or "look here". Green says online, ember belongs to the HUD scene; neither is used for actions.

**The Light-Not-Paint Rule.** Ember and mauve glows appear as low-alpha light (shadows, radial gradients, rings), not as large solid fills. The only solid mauve surfaces are the primary button, pins and the selected chip.

## Typography

**Display Font:** Sora (500-700), with system-ui fallback
**Body Font:** Inter (400-600, normal and italic), with system-ui fallback
**Label/Mono Font:** system monospace stack (ui-monospace, Cascadia Code, SF Mono, Consolas) for code and the checksum

**Character:** Sora is set large, heavy and tight, close to the KOTH wordmark; Inter is the client's own UI voice and carries everything functional. The pairing reads as "a game client's marketing page written by the client".

### Hierarchy
- **Display** (Sora 700, clamp(44px, 7.2vw, 96px), line-height 0.95, -0.04em): the hero headline only, two lines, second line in mauve. 42px on phones.
- **Headline** (Sora 600, clamp(32px, 4.4vw, 60px), 1.02, -0.035em): one per band, balanced wrap.
- **Title** (Sora 600, 20px, -0.02em): install step titles; the main step grows to clamp(24px, 2.2vw, 30px). The checksum title drops to 16px with no tracking.
- **Body** (Inter 400, 16px, 1.55): default text; pretty wrap.
- **Lead** (Inter 400, 17px, muted, max 38rem): the paragraph beside each band headline. The hero lead is clamp(16px, 1.3vw, 18.5px) in `#e3d5e1`, max 34rem.
- **UI** (Inter 600, 15.5px): buttons, legend titles, module names (15px). Button meta (file size) is 13px 500 at 72% opacity with tabular numerals.
- **Label** (Inter 600, 12.5px, 0.08em, uppercase): only the "Vanilla" / "KOTH" tags on the compare stage, which name the two sides of the image.
- **Wordmark** (Sora 700, 17px, 0.22em) over "client" (Inter 500, 8.5px, 0.52em, uppercase, muted). The footer repeats it at clamp(56px, 9vw, 128px) Sora 600 with "client" in Inter italic between two hairline rules.

### Named Rules
**The Tight Display Rule.** Sora headlines always carry negative tracking (-0.02em to -0.04em) and line-height at or below 1.02. Only the wordmark is tracked open.

**The Tabular Numbers Rule.** Version lines, file sizes and result counts use tabular numerals.

## Layout

Content bands are centred at a 1320px max width with a fluid gutter of clamp(20px, 5vw, 72px). Each band opens with clamp(96px, 14vh, 168px) of top space, then a two-column head (headline 1.1fr, lead 0.9fr, bottom-aligned, 24px / 64px gaps) and clamp(32px, 5vh, 56px) below it. The footer sits clamp(120px, 18vh, 200px) below the last band.

The hero is a 100svh (min 620px, 640px on phones) sticky stage. As the visitor scrolls the first 85% of a viewport, a scroll variable drives 0-18px of inset padding, 0-24px of corner radius and a growing drop shadow, so the full-bleed stage settles into a framed window. Hero copy sits bottom-left over the vanilla side on a radial plum scrim.

The nav is a floating bar, 14px from the top, centred, min(100% - 28px, 1180px) wide, three columns: wordmark, section links, Discord.

Recurring gaps: 6px (chips), 10-12px (button groups, icon-text), 16-20px (panel padding, stacked blocks), 24px (legend grid), 64px (band head columns).

Breakpoints: at 980px the nav drops its section links, band heads, search header, module list, install steps, checksum row and footer go single column, and the legend goes to two columns. At 640px the legend is one column, hero buttons stretch to full width, pins shrink to 24px (18px on the HUD), the module-browser capture re-crops to the Wings & Halos settings and preview, and the nav Discord button shows its icon only.

## Elevation & Depth

Depth comes from three layers: the fixed sky (nebula and stars) far behind, glass panels that blur it, and captures that float above on deep, soft, plum-black shadows. Shadows are always soft, diffuse and tinted toward the ground colour; there are no hard offset shadows. Accent elements add a coloured glow under them instead of more darkness.

### Shadow Vocabulary
- **Capture float** (`box-shadow: 0 40px 90px rgba(4, 2, 6, 0.6), 0 8px 24px rgba(4, 2, 6, 0.4)`): annotated captures and the module-browser capture.
- **Panel float** (`box-shadow: 0 30px 70px rgba(4, 2, 6, 0.5)`): the module search panel.
- **Nav float** (`box-shadow: 0 10px 30px rgba(6, 3, 8, 0.35)`): the floating nav.
- **Mauve lift** (`box-shadow: 0 1px 0 rgba(255,255,255,0.45) inset, 0 10px 28px rgba(197,140,186,0.28), 0 2px 6px rgba(10,4,10,0.4)`): the primary button; deepens to 16px 38px at 0.38 on hover.
- **Glass bead** (`box-shadow: 0 1px 0 rgba(255,255,255,0.35) inset, 0 12px 30px rgba(6,3,8,0.45)`): the compare handle.
- **Pin halo** (`box-shadow: 0 0 0 4px rgba(214,164,204,0.25), 0 6px 16px rgba(6,3,8,0.5)`): capture pins.
- **Ember relight** (`box-shadow: 0 0 0 1px rgba(255,236,250,0.55), 0 0 26px rgba(242,146,47,0.35)`): relit HUD widgets.

### Named Rules
**The Inset Highlight Rule.** Raised glass and mauve controls carry a 1px white inset highlight on their top edge; flat panels do not.

## Shapes

Everything is rounded, never sharp. Radii scale with size: 6-7px for code and badges, 9-10px for chips, nav links and small buttons, 12px for fields and list rows, 14px for primary buttons, 16px for the checksum row, 18px for the nav, 24px for captures and large panels, full circles for pins, step numerals, the status dot and the compare handle, and 99px pills for the compare tags. Edges are drawn with 1px light hairlines rather than fills. The crown-over-peaks mark (stroked SVG with a mint gem, `#7fe0b0`) is the only angular form and is reserved for the brand.

## Components

### Buttons
Tactile glass, one mauve.
- **Shape:** 14px radius, 52px tall, 0 22px padding, icon + label + optional muted meta (file size).
- **Primary:** vertical gradient from `#e2b6d9` to Deep Mauve, Mauve Ink text, 1px `rgba(255,240,252,0.5)` border, Mauve lift shadow. Used for Download only.
- **Glass (secondary):** translucent plum `rgba(24,17,27,0.55)` with 14px backdrop blur, Strong Hairline border, Petal White text. Used for Discord.
- **Hover / Active:** lift 2px over 0.35s on the ease-out curve; active snaps back in 0.08s. Primary deepens its glow; glass brightens its fill and border.
- **Small outline:** nav Discord and Copy buttons, 10-12px radius, Strong Hairline border, transparent fill that brightens to 7% white on hover.

### Chips
- **Style:** 9px radius, 6px 12px padding, Inter 500 13px, Strong Hairline border, transparent, muted text.
- **State:** selected chip fills mauve with Mauve Ink text (`aria-pressed`); hover brightens text and border.

### Cards / Containers
- **Corner Style:** 24px for captures, search panel and install steps; 16px for the checksum row.
- **Background:** Glass Plum with 18-22px backdrop blur for panels; Panel Plum behind captures.
- **Shadow Strategy:** Capture float or Panel float (see Elevation).
- **Border:** 1px Strong Hairline outer edge; inner divisions with 1px Hairline.
- **Internal Padding:** 18px (search panel) to clamp(24px, 3vw, 40px) (install steps).
- **Install steps:** one joined glass strip of three steps (1.4fr / 1fr / 1fr), the first tinted with a faint mauve gradient and a filled mauve numeral; the others use outlined mauve numerals.

### Inputs / Fields
- **Style:** 50px tall, 12px radius, Strong Hairline border, 4% white fill, inline search icon in Faint, Inter 15.5px, mauve caret.
- **Focus:** border turns mauve, fill tints to 7% mauve, the icon turns mauve.

### Navigation
- **Style:** floating bar, 18px radius, Hairline border, opaque `#130d16` fill, Nav float shadow. Links are Inter 14px muted with 10px-radius hover wells (6% white). Collapses to wordmark + icon-only Discord on small screens.

### Compare Stage (signature)
The hero is a draggable before/after: the vanilla capture is clipped over the KOTH capture at `--pos`. A 2px white seam with a soft mauve glow marks the split; a 56px circular glass handle with a double-arrow icon sits on it (scales 1.08 and tints mauve on hover or drag). Pointer, touch and keyboard (arrows 3%, Shift 10%, Home/End) drive one position; the handle is an ARIA slider. On load, after 900ms, the handle sweeps 50 to 74 to 30 to 50 over 2600ms, cancelled by any input and skipped under reduced motion. Uppercase pill tags name each side and fade out as the seam approaches them. The KOTH capture enters with a 1.8s blur-to-sharp settle.

The vanilla side currently shows a gridded placeholder ("Vanilla capture goes here") because the owner asset `public/shots/vanilla.webp` is pending. The placeholder is a stand-in, not part of the system; it disappears once the file exists.

### Annotated Capture (signature)
A real in-game capture in a 24px glass frame with numbered mauve pins at exact positions, paired with a numbered legend below (four columns, each entry under a 1px hairline rule, mauve counter, Inter 600 title, muted note). The HUD variant dims the whole frame (brightness 0.3, saturation 0.55) as it scrolls into view and relights each widget at full brightness in place, cut from the same capture, with an Ember relight outline.

### Module Search
A glass panel under the module-browser capture: search field and category chips on one row, a tabular result count, then a two-column scrolling list of module rows (12px radius, 5% white hover well, Inter 600 name, muted description, a small mauve-tinted category badge) that fades out at the bottom edge with a mask.

### Motion
Two curves: ease-out `cubic-bezier(0.16, 1, 0.3, 1)` for all state changes and entrances, ease-soft `cubic-bezier(0.22, 1, 0.36, 1)` for the 60s nebula drift. Hero copy enters once (rise 18px from 8px blur over 1.2s, staggered 0.12s). Below the fold, scroll-driven reveals (where `animation-timeline: view()` is supported) give each block its own entrance: band heads and the checksum rise, captures focus from blur and 96% scale, legend entries and steps rise in a stagger, the search panel lifts, the HUD scene dims. Stars twinkle and parallax at three depths. With reduced motion every one of these is off and content is shown settled.

## Do's and Don'ts

### Do:
- **Do** prove features with the owner's real captures, annotated with numbered mauve pins and a matching legend.
- **Do** keep mauve as the single action colour: one primary button per group, the rest glass.
- **Do** build surfaces as glass: translucent plum fill, backdrop blur, 1px light hairline border, 10-24px radius.
- **Do** set headlines in Sora with negative tracking and pair each with a muted Inter lead.
- **Do** give every animation a reduced-motion fallback that shows the content settled.
- **Do** use soft, plum-tinted shadows and coloured glows for depth.

### Don't:
- **Don't** present features as a grid of icon cards; point at the real capture instead.
- **Don't** add uppercase tracked kickers above headlines; uppercase labels exist only as the compare stage's side tags.
- **Don't** use ember or online green for actions, links or headline text.
- **Don't** use hard offset shadows or sharp corners.
- **Don't** fill large areas with solid mauve; it is light and accent, not a background.
