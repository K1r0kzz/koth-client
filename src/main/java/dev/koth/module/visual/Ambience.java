package dev.koth.module.visual;

import dev.koth.BoolSetting;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.SkyColorEvent;
import dev.koth.event.FogEvent;
import dev.koth.event.TimeOfDayEvent;
import java.awt.Color;
import java.util.function.Predicate;

public class Ambience extends Module {
    private BoolSetting fog;
    private FloatSetting start;
    private FloatSetting end;
    private ColorSetting color;
    private BoolSetting coverHorizonBand;
    private BoolSetting sky;
    private ColorSetting skyColor;
    private BoolSetting customTime;
    private IntSetting time;

    public Ambience() {
        dev.koth.ui.bridge.Bootstrap.pre(this);
        this.skyColor.visibleWhen((Predicate<Color>)ignored -> this.sky.getValue());
        this.color.visibleWhen((Predicate<Color>)ignored -> this.fog.getValue());
        this.time.visibleWhen((Predicate<Integer>)ignored -> this.customTime.getValue());
        this.coverHorizonBand.visibleWhen((Predicate<Boolean>)ignored -> this.fog.getValue());
        this.start.visibleWhen((Predicate<Float>)ignored -> this.fog.getValue());
        this.end.visibleWhen((Predicate<Float>)ignored -> this.fog.getValue());
    }

    @Subscribe
    public void onFog(FogEvent event) {
        if (this.fog.getValue() && this.color.getValue() != null) {
            float fogStart = Math.min(this.start.getValue(), this.end.getValue());
            float fogEnd = Math.max(this.start.getValue(), this.end.getValue());
            event.setStart(fogStart);
            event.setEnd(fogEnd);
            event.setColor(dev.koth.math.UiMath.resolveColor(this.color.getValue(), false));
            if (this.coverHorizonBand.getValue()) {
                event.setSkyEnd(fogEnd);
            }

            event.cancel();
        }
    }

    @Subscribe
    public void onSkyColor(SkyColorEvent event) {
        if (this.sky.getValue() && this.skyColor.getValue() != null) {
            Color newSkyColor = dev.koth.math.UiMath.resolveColor(this.skyColor.getValue(), false);
            event.setSkyColor(newSkyColor);
            event.setHorizonColor(newSkyColor);
            event.cancel();
        }
    }

    @Subscribe
    public void onTimeOfDay(TimeOfDayEvent event) {
        if (this.customTime.getValue()) {
            event.setTime((long)this.time.getValue().intValue());
            event.cancel();
        }
    }
}
