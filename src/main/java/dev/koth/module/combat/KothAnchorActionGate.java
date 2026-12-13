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

import java.util.Objects;

/** One in-flight block interaction until its state changes, with bounded retry after lag/rejection. */
public final class KothAnchorActionGate {
    private Object before;
    private long sentAt;
    private boolean pending;
    public void sent(Object state,long now) { before=state;sentAt=now;pending=true; }
    public boolean waiting(Object current,long now) {
        if (!pending) return false;
        if (!Objects.equals(before,current) || now-sentAt >= 750) { clear(); return false; }
        return true;
    }
    public void clear() { pending=false;before=null; }
}
