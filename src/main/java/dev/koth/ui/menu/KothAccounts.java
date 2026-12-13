package dev.koth.ui.menu;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.slf4j.LoggerFactory;

/**
 * Account switcher through the In-Game Account Switcher mod (IAS, LGPL-3.0, by VidTu), when the player has it in
 * their mods folder. KOTH does not ship IAS. Its account screen is opened by reflection, so nothing breaks if it is
 * missing (the Accounts button is simply hidden), and sign-in stays in IAS and Microsoft's own pages: KOTH never
 * sees a password or token.
 */
public final class KothAccounts {
    private static final String SCREEN = "ru.vidtu.ias.screen.AccountScreen";

    private KothAccounts() {}

    public static boolean available() {
        return FabricLoader.getInstance().isModLoaded("ias");
    }

    /** Opens the IAS account list; closing it returns to parent. False when IAS is missing or changed. */
    public static boolean open(Screen parent) {
        if (!available()) return false;
        try {
            Screen screen = (Screen) Class.forName(SCREEN).getConstructor(Screen.class).newInstance(parent);
            MinecraftClient.getInstance().setScreen(screen);
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
            LoggerFactory.getLogger("KOTH").warn("Could not open the In-Game Account Switcher screen", failure);
            return false;
        }
    }
}
