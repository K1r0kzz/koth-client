package dev.koth.module.visual;

import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.HealthIndicatorEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Formatting;

public class HealthIndicators extends Module {
    public HealthIndicators() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    @Subscribe
    public void onHealthIndicator(HealthIndicatorEvent event) {
        if (event.getPlayer() == null) {
            return;
        }
        float health = (float)Math.ceil(this.getTotalHealth(event.getPlayer()));
        event.setSuffix(" | " + String.valueOf(this.getHealthColor(health)) + (int)health + String.valueOf(Formatting.RESET) + " | ");
        event.cancel();
    }

    private Formatting getHealthColor(float health) {
        if (health <= 5.0F) {
            return Formatting.RED;
        } else if (health <= 10.0F) {
            return Formatting.GOLD;
        } else if (health <= 15.0F) {
            return Formatting.YELLOW;
        } else {
            return health <= 20.0F ? Formatting.GREEN : Formatting.DARK_GREEN;
        }
    }

    private float getTotalHealth(PlayerEntity player) {
        return player.getHealth() + player.getAbsorptionAmount();
    }
}
