package dev.koth.mixin;

import dev.koth.bots.BotNotice;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The bots' chat lines in KOTH's look: a coloured badge with the bot's name, then the message. */
@Mixin(ClientPlayerEntity.class)
public abstract class BotNoticeChatMixin {
    @ModifyVariable(method = "sendMessage(Lnet/minecraft/text/Text;Z)V", at = @At("HEAD"), argsOnly = true, require = 0)
    private Text koth$botChat(Text message) {
        try {
            return BotNotice.chat(message);
        } catch (RuntimeException error) {
            return message;
        }
    }
}
