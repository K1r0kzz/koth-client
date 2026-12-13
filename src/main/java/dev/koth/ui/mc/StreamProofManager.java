package dev.koth.ui.mc;

/** KothVisuals's stream-proof redirection is not ported: visuals always draw to the main framebuffer. */
public final class StreamProofManager {
    private StreamProofManager() {}
    public static boolean shouldHideMainWorldShaders() { return false; }
    public static boolean shouldRedirectVisuals() { return false; }
    public static int getVisualsFramebufferId() { return 0; }
    public static boolean shouldSuppressEvent(Object event) { return false; }
}
