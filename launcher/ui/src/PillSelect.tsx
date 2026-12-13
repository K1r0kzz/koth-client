import { useEffect, useId, useRef, useState } from "react";
import { CheckIcon, ChevronIcon } from "./Icons";

export type PillOption<V extends string> = {
  value: V;
  label: string;
  hint?: string;
  disabled?: boolean;
  dot?: "current" | "update" | "none";
  /** Options sharing a group render under one heading, in first-seen order. */
  group?: string;
};

/** Room between the top of the window and the menu: the top bar plus a gap. */
const TOP_CLEARANCE = 92;

/** A glass pill that opens a listbox upward. Keyboard: arrows, Home/End, Enter/Space, Escape. */
export function PillSelect<V extends string>({
  label,
  icon,
  value,
  options,
  placeholder,
  onChange,
  badge,
  disabled,
}: {
  label: string;
  icon: React.ReactNode;
  value: V | null;
  options: PillOption<V>[];
  placeholder: string;
  onChange: (v: V) => void;
  badge?: string;
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const [maxHeight, setMaxHeight] = useState<number | undefined>(undefined);
  const root = useRef<HTMLDivElement>(null);
  const list = useRef<HTMLDivElement>(null);
  const button = useRef<HTMLButtonElement>(null);
  const id = useId();
  const current = options.find((o) => o.value === value) ?? null;
  const firstEnabled = options.findIndex((o) => !o.disabled);
  const lastEnabled = options.length - 1 - [...options].reverse().findIndex((o) => !o.disabled);

  // Options are rebuilt on every parent render; read them through a ref so an
  // unrelated re-render while the menu is open does not reset the arrow-key position.
  const latest = useRef({ options, value });
  latest.current = { options, value };

  useEffect(() => {
    if (!open) return;
    const close = (e: PointerEvent) => {
      if (!root.current?.contains(e.target as Node)) setOpen(false);
    };
    window.addEventListener("pointerdown", close);
    // The menu opens upward: cap it to the room above the pill so it never runs under the top bar.
    const top = button.current?.getBoundingClientRect().top;
    setMaxHeight(top ? Math.max(160, top - TOP_CLEARANCE) : undefined);
    const { options: opts, value: v } = latest.current;
    const selected = opts.findIndex((o) => o.value === v && !o.disabled);
    setActive(selected >= 0 ? selected : opts.findIndex((o) => !o.disabled));
    requestAnimationFrame(() => list.current?.focus());
    return () => window.removeEventListener("pointerdown", close);
  }, [open]);

  useEffect(() => {
    if (open && active >= 0) document.getElementById(`${id}-opt-${active}`)?.scrollIntoView({ block: "nearest" });
  }, [open, active, id]);

  const closeToButton = () => {
    setOpen(false);
    requestAnimationFrame(() => button.current?.focus());
  };

  const move = (dir: number) => {
    if (firstEnabled < 0) return;
    let i = active;
    for (let n = 0; n < options.length; n++) {
      i = (i + dir + options.length) % options.length;
      if (!options[i].disabled) break;
    }
    setActive(i);
  };

  const pick = (o: PillOption<V> | undefined) => {
    if (!o || o.disabled) return;
    onChange(o.value);
    closeToButton();
  };

  const onKey = (e: React.KeyboardEvent) => {
    if (e.key === "ArrowDown") (e.preventDefault(), move(1));
    else if (e.key === "ArrowUp") (e.preventDefault(), move(-1));
    else if (e.key === "Home") (e.preventDefault(), firstEnabled >= 0 && setActive(firstEnabled));
    else if (e.key === "End") (e.preventDefault(), firstEnabled >= 0 && setActive(lastEnabled));
    else if (e.key === "Enter" || e.key === " ") (e.preventDefault(), pick(options[active]));
    else if (e.key === "Escape") (e.preventDefault(), closeToButton());
    else if (e.key === "Tab") setOpen(false);
  };

  const groups: { name: string | undefined; items: [PillOption<V>, number][] }[] = [];
  options.forEach((o, i) => {
    const g = groups.find((x) => x.name === o.group);
    if (g) g.items.push([o, i]);
    else groups.push({ name: o.group, items: [[o, i]] });
  });

  const renderOption = ([o, i]: [PillOption<V>, number]) => (
    <div
      key={o.value}
      id={`${id}-opt-${i}`}
      role="option"
      aria-selected={o.value === value}
      aria-disabled={o.disabled || undefined}
      className={`menu-item${i === active ? " is-active" : ""}`}
      onPointerEnter={() => !o.disabled && setActive(i)}
      onClick={() => pick(o)}
    >
      <span className="menu-main">
        {o.dot && o.dot !== "none" ? <i className={`dot dot-${o.dot}`} aria-hidden="true" /> : null}
        <span className="menu-label">{o.label}</span>
      </span>
      {o.hint ? <span className="menu-hint">{o.hint}</span> : null}
      <span className="menu-check">{o.value === value ? <CheckIcon size={16} /> : null}</span>
    </div>
  );

  return (
    <div className={`pill-select${open ? " is-open" : ""}`} ref={root}>
      <button
        type="button"
        className="pill"
        ref={button}
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={`${id}-list`}
        disabled={disabled}
        onClick={() => setOpen((o) => !o)}
        onKeyDown={(e) => {
          if (e.key === "ArrowUp" || e.key === "ArrowDown") (e.preventDefault(), setOpen(true));
        }}
      >
        <span className="pill-icon">{icon}</span>
        <span className="pill-label">{label}</span>
        <span className="pill-value">
          {current?.dot && current.dot !== "none" ? <i className={`dot dot-${current.dot}`} aria-hidden="true" /> : null}
          <span className="pill-text">{current ? current.label : placeholder}</span>
        </span>
        {badge ? <span className="pill-badge">{badge}</span> : null}
        <span className="pill-chevron">
          <ChevronIcon size={16} />
        </span>
      </button>
      {open ? (
        <div
          className="menu"
          role="listbox"
          id={`${id}-list`}
          aria-label={label}
          tabIndex={-1}
          ref={list}
          style={{ maxHeight }}
          aria-activedescendant={active >= 0 ? `${id}-opt-${active}` : undefined}
          onKeyDown={onKey}
        >
          {groups.map((g, gi) =>
            g.name ? (
              <div key={g.name} role="group" aria-labelledby={`${id}-g-${gi}`} className="menu-section">
                <div className="menu-group" id={`${id}-g-${gi}`}>
                  {g.name}
                </div>
                {g.items.map(renderOption)}
              </div>
            ) : (
              g.items.map(renderOption)
            ),
          )}
        </div>
      ) : null}
    </div>
  );
}
