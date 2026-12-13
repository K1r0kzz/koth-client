package dev.koth.module.misc;

import dev.koth.combat.PortModule;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/**
 * Freelook: look around your player in third person without turning it. In Camera mode the mouse moves the camera
 * and the arrow keys turn the player; in Player mode the mouse turns the player and the arrows move the camera.
 */
public final class KothFreelook extends PortModule {
    public static final String NAME = "Freelook";
    private static KothFreelook instance;

    private float cameraYaw, cameraPitch;
    private Perspective before;

    public KothFreelook() {
        super(NAME);
        instance = this;
    }

    public static KothFreelook get() { return instance; }

    private boolean cameraModeSetting() { return is("Mode", "Camera"); }
    private boolean togglePerspective() { return bool("Toggle Perspective"); }
    private boolean throughWalls() { return bool("Through Walls"); }
    private float sensitivity() { return num("Camera Sensitivity"); }
    private boolean arrows() { return bool("Arrows Control Opposite"); }
    private float arrowSpeed() { return num("Arrow Speed"); }

    @Override
    public void onEnable() {
        if (mc.player == null) return;
        cameraYaw = mc.player.getYaw();
        cameraPitch = mc.player.getPitch();
        before = mc.options.getPerspective();
        if (before != Perspective.THIRD_PERSON_BACK && togglePerspective()) mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    @Override
    public void onDisable() {
        if (before != null && mc.options.getPerspective() != before && togglePerspective()) mc.options.setPerspective(before);
        before = null;
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        if (arrows() && mc.currentScreen == null) {
            long window = mc.getWindow().getHandle();
            boolean left = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT) == GLFW.GLFW_PRESS;
            boolean right = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT) == GLFW.GLFW_PRESS;
            boolean up = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_UP) == GLFW.GLFW_PRESS;
            boolean down = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_DOWN) == GLFW.GLFW_PRESS;
            float step = 0.5F * (int) (arrowSpeed() * 2.0F);
            float dx = (right ? step : 0) - (left ? step : 0);
            float dy = (down ? step : 0) - (up ? step : 0);
            if (dx != 0 || dy != 0) {
                if (cameraModeSetting()) {
                    mc.player.setYaw(mc.player.getYaw() + dx);
                    mc.player.setPitch(mc.player.getPitch() + dy);
                } else {
                    cameraYaw += dx;
                    cameraPitch += dy;
                }
            }
        }
        mc.player.setPitch(MathHelper.clamp(mc.player.getPitch(), -90.0F, 90.0F));
        cameraPitch = MathHelper.clamp(cameraPitch, -90.0F, 90.0F);
    }

    private boolean on() { return isEnabled() && mc.player != null; }

    /** The camera uses the freelook angles (never while Freecam has the view). */
    public static boolean steersCamera() {
        KothFreelook freelook = instance;
        return freelook != null && freelook.on() && !KothFreecam.detached();
    }

    public static boolean seeThroughWalls() {
        KothFreelook freelook = instance;
        return steersCamera() && freelook.throughWalls();
    }

    /** Camera mode: the mouse turns the camera instead of the player. */
    public static boolean mouseMovesCamera() {
        KothFreelook freelook = instance;
        return freelook != null && freelook.on() && freelook.cameraModeSetting();
    }

    public static float yaw() { return instance.cameraYaw; }

    public static float pitch() { return instance.cameraPitch; }

    public static void look(double dx, double dy) {
        KothFreelook freelook = instance;
        float sens = freelook.sensitivity();
        if (sens <= 0.0F) sens = 1.0F;
        freelook.cameraYaw += (float) (dx / sens);
        freelook.cameraPitch = MathHelper.clamp(freelook.cameraPitch + (float) (dy / sens), -90.0F, 90.0F);
    }
}
