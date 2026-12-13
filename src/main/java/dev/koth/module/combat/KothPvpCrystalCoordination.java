package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import java.lang.reflect.Method;

/** Bridge source interaction reservations to the destination's existing anchor tick clock. */
public final class KothPvpCrystalCoordination {
    private final Method tick, available, record, sequence;
    private final Object crystalSequence;

    public KothPvpCrystalCoordination() {
        try {
            tick = Class.forName("dev.koth.engine.entity.ClientThreadUtils").getMethod("getTime");
            var gate = Class.forName("dev.koth.engine.utils.AnchorMacroUtils");
            available = gate.getMethod("canInteractAt", long.class);
            record = gate.getMethod("recordInteractTime", long.class);
            crystalSequence = KothRuntimeModules.runtimeSource("Auto Hit Crystal V2");
            sequence = crystalSequence == null ? null : crystalSequence.getClass().getMethod("ownsCrystalSequence");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot connect Auto Crystal to the installed interaction coordinator", error);
        }
    }

    public boolean blocked() {
        try { return !(boolean)available.invoke(null, (long)tick.invoke(null)); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read interaction reservation", error); }
    }

    public void record() {
        try { record.invoke(null, (long)tick.invoke(null)); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot record crystal interaction", error); }
    }

    public boolean otherCrystalActive() {
        try { return sequence != null && (boolean)sequence.invoke(crystalSequence); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read crystal sequence ownership", error); }
    }
}
