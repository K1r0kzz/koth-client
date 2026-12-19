import type { ReactNode } from "react";

/** One pinned stop of the journey: its blocks on one side, its words on the other. */
export function Chapter({ scene, title, right, children }: { scene: string; title: string; right?: boolean; children: ReactNode }) {
  return (
    <section id={scene} className="pin" data-scene={scene} aria-labelledby={`${scene}-title`}>
      <div className="view">
        <div className={right ? "words right" : "words"}>
          <h2 id={`${scene}-title`}>{title}</h2>
          {children}
        </div>
      </div>
    </section>
  );
}
