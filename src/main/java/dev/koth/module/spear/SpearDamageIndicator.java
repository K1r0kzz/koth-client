package dev.koth.module.spear;

import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.type.KineticWeaponComponent;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp SpearDamageIndicator: while charging a netherite spear it shows, under the crosshair, the damage the
 * charge would deal to the closest player (from your relative speed), with a red-to-green bar and LETHAL at 20.
 */
public final class SpearDamageIndicator extends PortModule {
    private static final float LETHAL = 20.0F;
    private float shown, scale;
    private long lastFrame;

    public SpearDamageIndicator() { super("Spear Damage Indicator"); }

    @Override public void onRenderHud(DrawContext context, float tickDelta) {
        boolean charging = Inv.holding(Items.NETHERITE_SPEAR) && mc.player.isUsingItem();
        PlayerEntity target = charging ? Targets.closestPlayer() : null;
        long now = System.currentTimeMillis();
        float step = lastFrame == 0 ? 0 : (now - lastFrame) / 500.0F;
        lastFrame = now;
        scale = MathHelper.clamp(scale + (target != null ? step : -step), 0.0F, 1.0F);
        float eased = backInOut(scale);
        if (eased <= 0.01F) return;

        Vec3d look = mc.player.getRotationVector();
        double mine = look.dotProduct(KineticWeaponComponent.getAmplifiedMovement(mc.player));
        double base = mc.player.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE);
        double theirs = target == null ? 0.0 : look.dotProduct(KineticWeaponComponent.getAmplifiedMovement(target));
        float damage = (float)base + MathHelper.floor(Math.max(0.0, mine - theirs) / 2.0);
        shown = MathHelper.lerp(Math.min(1.0F, Port.frameFactor() * 40.0F / 5.0F), shown, damage);

        float width = 64.0F, height = 20.0F;
        float x = context.getScaledWindowWidth() / 2.0F - width / 2.0F, y = context.getScaledWindowHeight() / 2.0F + 30.0F;
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x + width / 2.0F, y + height / 2.0F);
        matrices.scale(eased, eased);
        matrices.translate(-x - width / 2.0F, -y - height / 2.0F);
        context.fill((int)x, (int)y, (int)(x + width), (int)(y + height), 0x960E0E0E);
        String label = shown >= LETHAL ? "LETHAL" : "Damage: " + (int)shown + "HP";
        float progress = MathHelper.clamp(shown / LETHAL, 0.0F, 1.0F);
        float barX = x + 7.0F, barY = y + height - 4.0F - 3.0F, barWidth = width - 14.0F;
        context.fill((int)barX, (int)barY, (int)(barX + barWidth), (int)(barY + 4.0F), 0x5A000000);
        if (barWidth * progress > 0.0F) {
            int bar = (220 << 24) | ((int)((1.0F - progress) * 255.0F) << 16) | ((int)(progress * 255.0F) << 8);
            context.fill((int)barX, (int)barY, (int)(barX + barWidth * progress), (int)(barY + 4.0F), bar);
        }
        int textWidth = mc.textRenderer.getWidth(label);
        context.drawText(mc.textRenderer, label, (int)(x + (width - textWidth) / 2.0F), (int)(y + 3.0F), 0xFFFFFFFF, false);
        matrices.popMatrix();
    }

    private static float backInOut(float t) {
        float c1 = 1.70158F, c2 = c1 * 1.525F;
        return t < 0.5F
            ? (float)(Math.pow(2 * t, 2) * ((c2 + 1) * 2 * t - c2)) / 2
            : (float)(Math.pow(2 * t - 2, 2) * ((c2 + 1) * (t * 2 - 2) + c2) + 2) / 2;
    }
}
