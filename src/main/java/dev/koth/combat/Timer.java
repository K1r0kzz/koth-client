package dev.koth.combat;


/** Pvp's millisecond stopwatch (RenderHelper27). */
public final class Timer {
    private long start = System.currentTimeMillis();

    public boolean passed(float ms) { return (float)(System.currentTimeMillis() - start) > ms; }
    public boolean passed(PortModule.Range range) { return passed(range.rolled()); }
    public float elapsed() { return (float)(System.currentTimeMillis() - start); }
    public void reset() { start = System.currentTimeMillis(); }
}
