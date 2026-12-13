package dev.koth.client;

import dev.koth.EventBus;
import dev.koth.Module;
import dev.koth.render.FontManager;
import dev.koth.util.FrameDeltaTimer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;

/** The KothVisuals services the ported visuals reach through KothVisuals.* (only what they use). */
public final class KothVisuals {
    public static EventBus eventBus = new EventBus();
    public static FontManager fontManager = new FontManager();
    public static final ModuleManager moduleManager = new ModuleManager();
    public static final FriendManager friendManager = new FriendManager();
    public static FrameDeltaTimer frameDeltaTimer;
    /** KothVisuals's anti-bot filter is not ported; null means every entity is a valid target. */
    public static BotFilter botFilter;
    public static final InventorySwapQueue inventorySwapQueue = new InventorySwapQueue();
    public static final NotificationManager notificationManager = new NotificationManager();
    private KothVisuals() {}

    public static void ensureStarted() { if (frameDeltaTimer == null) frameDeltaTimer = new FrameDeltaTimer(); }

    public static final class ModuleManager {
        private final List<Module> pendingEnable = new ArrayList<>(), pendingDisable = new ArrayList<>();
        /** KothVisuals's menu module (its colour is the fallback accent); not ported, the KOTH accent is used. */
        public Menu getMenu() { return null; }
        public void queueEnable(Module module) { pendingEnable.add(module); }
        public void queueDisable(Module module) { pendingDisable.add(module); }
        /** Runs queued onEnable/onDisable calls once a world is loaded. */
        public void flush() {
            for (Module module : List.copyOf(pendingEnable)) if (module.isEnabled()) module.onEnable();
            for (Module module : List.copyOf(pendingDisable)) if (!module.isEnabled()) module.onDisable();
            pendingEnable.clear();
            pendingDisable.clear();
        }
    }
    public static final class Menu {
        public dev.koth.ColorSetting getMenuColor() { return null; }
    }
    /** KothVisuals notifications, shown as KOTH notices. */
    public static final class NotificationManager {
        public void addNotification(String title, String message, long durationMs, Object type) {
            if (dev.koth.combat.Port.host() != null) dev.koth.combat.Port.host().notify(title, message);
        }
    }
    public static final class FriendManager {
        public boolean isFriend(String name) { return dev.koth.combat.Port.host() != null && dev.koth.combat.Port.host().friend(name); }
    }
    public static final class BotFilter {
        public boolean isValidTarget(Entity entity) { return true; }
    }
    public static final class InventorySwapQueue {
        public void requestSwap(int slotId, int hotbarSlot) {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc.player == null || mc.interactionManager == null) return;
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slotId, hotbarSlot, net.minecraft.screen.slot.SlotActionType.SWAP, mc.player);
        }
    }
}
