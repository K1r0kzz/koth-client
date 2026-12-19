package dev.koth.hud;

/** Shows the private frame to the player in a window that capture tools leave out. */
interface KothCaptureSurface extends AutoCloseable {
    /** Shows Minecraft's color texture {@code texture} ({@code width} x {@code height}) over the game window. */
    void present(int texture, int width, int height);

    void hide();

    /** True when hooks that capture swap-chain presents (OBS Game Capture, Discord) never see this surface. */
    boolean safeFromGameCapture();

    @Override
    void close();
}
