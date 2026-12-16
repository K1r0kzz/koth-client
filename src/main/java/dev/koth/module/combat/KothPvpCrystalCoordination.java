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
        Method tickMethod = null, availableMethod = null, recordMethod = null, sequenceMethod = null;
        Object source = null;
        try {
            tickMethod = Class.forName("dev.koth.engine.entity.ClientThreadUtils").getMethod("getTime");
            var gate = Class.forName("dev.koth.engine.utils.AnchorMacroUtils");
            availableMethod = gate.getMethod("canInteractAt", long.class);
            recordMethod = gate.getMethod("recordInteractTime", long.class);
            source = KothRuntimeModules.runtimeSource("Auto Hit Crystal V2");
            sequenceMethod = source == null ? null : source.getClass().getMethod("ownsCrystalSequence");
        } catch (ClassNotFoundException missing) {
            // No module engine (PvP edition): no shared interaction reservations to honour.
            tickMethod = availableMethod = recordMethod = sequenceMethod = null;
            source = null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot connect Auto Crystal to the installed interaction coordinator", error);
        }
        tick = tickMethod;
        available = availableMethod;
        record = recordMethod;
        sequence = sequenceMethod;
        crystalSequence = source;
    }

    public boolean blocked() {
        if (available == null || tick == null) return false;
        try { return !(boolean)available.invoke(null, (long)tick.invoke(null)); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read interaction reservation", error); }
    }

    public void record() {
        if (record == null || tick == null) return;
        try { record.invoke(null, (long)tick.invoke(null)); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot record crystal interaction", error); }
    }

    public boolean otherCrystalActive() {
        try { return sequence != null && (boolean)sequence.invoke(crystalSequence); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot read crystal sequence ownership", error); }
    }
}
