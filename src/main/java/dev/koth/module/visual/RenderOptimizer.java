package dev.koth.module.visual;

import dev.koth.BoolSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.FireOverlayEvent;
import dev.koth.event.LoadingScreenEvent;
import dev.koth.event.FullBrightEvent;
import dev.koth.event.HurtCamEvent;
import dev.koth.event.AddParticleEvent;
import dev.koth.event.RainGradientEvent;
import dev.koth.event.FrameEvent;
import dev.koth.event.OverlayMessageEvent;
import dev.koth.event.RenderScoreboardEvent;
import dev.koth.event.ScreenBackgroundEvent;

public class RenderOptimizer extends Module {
    public RenderOptimizer() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
    }

    private BoolSetting hurtCam;
    private BoolSetting fire;
    private BoolSetting particles;
    private BoolSetting backgroundTint;
    private BoolSetting fullBright;
    private BoolSetting removeWeather;
    private BoolSetting shortenLoadingScreen;
    private BoolSetting noScoreboard;
    private BoolSetting noTitle;
    private BoolSetting noHotbarText;

    @Subscribe
    public void onHurtCam(HurtCamEvent event) {
        if (this.hurtCam.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onFireOverlay(FireOverlayEvent event) {
        if (this.fire.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onAddParticle(AddParticleEvent event) {
        if (this.particles.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onScreenBackground(ScreenBackgroundEvent event) {
        if (this.backgroundTint.getValue() && mc.world != null) {
            event.cancel();
        }
    }

    @Subscribe
    public void onFullBright(FullBrightEvent event) {
        if (this.fullBright.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onRainGradient(RainGradientEvent event) {
        if (this.removeWeather.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onLoadingScreen(LoadingScreenEvent event) {
        if (this.shortenLoadingScreen.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onRenderScoreboard(RenderScoreboardEvent event) {
        if (this.noScoreboard.getValue()) {
            event.cancel();
        }
    }

    @Subscribe
    public void onFrame(FrameEvent event) {
        if (this.noTitle.getValue() && mc.inGameHud != null) {
            mc.inGameHud.clearTitle();
        }
    }

    @Subscribe
    public void onOverlayMessage(OverlayMessageEvent event) {
        if (this.noHotbarText.getValue()) {
            event.cancel();
        }
    }
}
