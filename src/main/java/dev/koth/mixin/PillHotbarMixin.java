package dev.koth.mixin;

import dev.koth.hud.pill.PillHotbar;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.option.AttackIndicator;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla hotbar texture pass with the pill hotbar; hearts, hunger, armour and XP stay vanilla. */
@Mixin(InGameHud.class)
public class PillHotbarMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private static Identifier HOTBAR_ATTACK_INDICATOR_BACKGROUND_TEXTURE;
    @Shadow @Final private static Identifier HOTBAR_ATTACK_INDICATOR_PROGRESS_TEXTURE;

    @Shadow private PlayerEntity getCameraPlayer() { throw new AssertionError(); }

    @Shadow private void renderHotbarItem(DrawContext context, int x, int y, RenderTickCounter tickCounter,
        PlayerEntity player, ItemStack stack, int seed) { throw new AssertionError(); }

    /** The vanilla hotbar shows the slots Auto Hit Crystal V2 goes through too. */
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerInventory;getSelectedSlot()I"), require = 0)
    private int koth$shownSlot(int selected) {
        return dev.koth.module.combat.HitCrystalBind.shownSlot(selected);
    }

    @Inject(method = "renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V", at = @At("HEAD"), cancellable = true)
    private void koth$pillHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (!PillHotbar.enabled()) return;
        PlayerEntity player = getCameraPlayer();
        if (player == null) return;
        ci.cancel();
        PillHotbar.render(context, player, (g, x, y, stack, seed) -> renderHotbarItem(g, x, y, tickCounter, player, stack, seed));

        // Vanilla's hotbar-mode attack indicator lives in the same method; same sprites and position.
        if (client.options.getAttackIndicator().getValue() != AttackIndicator.HOTBAR || client.player == null) return;
        float progress = client.player.getAttackCooldownProgress(0);
        if (progress >= 1) return;
        int centre = context.getScaledWindowWidth() / 2;
        int y = context.getScaledWindowHeight() - 20;
        int x = player.getMainArm().getOpposite() == Arm.RIGHT ? centre - 91 - 22 : centre + 91 + 6;
        int filled = (int)(progress * 19);
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR_ATTACK_INDICATOR_BACKGROUND_TEXTURE, x, y, 18, 18);
        context.drawGuiTexture(RenderPipelines.GUI_TEXTURED, HOTBAR_ATTACK_INDICATOR_PROGRESS_TEXTURE, 18, 18, 0, 18 - filled,
            x, y + 18 - filled, 18, filled);
    }
}
