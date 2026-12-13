package dev.koth.mixin;

import dev.koth.bots.BotNotice;
import net.minecraft.network.ClientConnection;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** When a bot logs you off, its reason shows on the disconnect screen in KOTH's look (the log-off itself is unchanged). */
@Mixin(ClientConnection.class)
public abstract class BotNoticeConnectionMixin {
    @ModifyVariable(method = "disconnect(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private Text koth$botLogoff(Text reason) {
        try {
            return BotNotice.logoff(reason);
        } catch (RuntimeException error) {
            return reason;
        }
    }
}
