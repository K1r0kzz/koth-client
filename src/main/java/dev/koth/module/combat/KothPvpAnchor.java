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

import java.util.ArrayList;
import net.minecraft.*;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

/** AnchorMacro's original place/charge/explode ordering, slot restoration and packet tracking. */
public final class KothPvpAnchor extends KothPvpCombatModule {
    private final ArrayList<BlockPos> owned = new ArrayList<>(), placedWithBind = new ArrayList<>();
    private boolean pressed, busy;
    private final KothAnchorActionGate actionGate = new KothAnchorActionGate();
    private BlockPos pendingPos;
    private int restoreOrigin = -1;
    private final java.util.function.IntPredicate bindPressed;
    private int restorePlace=-1,restoreCharge=-1,restoreExplode=-1;
    // Grim PacketOrderE: a slot change after the use packet but before the movement packet flags, and
    // ClientPlayerInteractionManager.tick() would sync an immediate swap-back in that window. Restore next tick instead.
    private int pendingSilent=-1;
    public KothPvpAnchor(KothSettings settings,KothCatalog.Entry entry) { this(settings,entry,null); }
    public KothPvpAnchor(KothSettings settings,KothCatalog.Entry entry,java.util.function.IntPredicate input) {
        super(settings,entry);bindPressed=input==null?key->KothPvpInventory.pressed(client,key):input;
    }
    @Override public void worldChanged() { owned.clear(); placedWithBind.clear(); pressed=false; busy=false; restorePlace=restoreCharge=restoreExplode=restoreOrigin=pendingSilent=-1; pendingPos=null; actionGate.clear(); }
    @Override public void tick19() {
        if (pendingSilent != -1) { KothPvpInventory.select(client,pendingSilent); pendingSilent=-1; }
        if (!interactive() || KothPvpCombat.crystalSequenceActive() || KothPvpCrystalEvents.interactionBlocked() || !delayReady()) return;
        if (flag("Only Own Anchors")) owned.removeIf(pos -> !KothPvpInventory.is(client,pos,"respawn_anchor"));
        restartAndReroll("Delay");
        // Carry the original slot through adjacent steps instead of briefly selecting it
        // between place/charge/explode. If no next step is possible, restore it now.
        restoreOrigin = restorePlace != -1 ? restorePlace : restoreCharge != -1 ? restoreCharge : restoreExplode;
        restorePlace=restoreCharge=restoreExplode=-1;
        busy=false;
        try {
            if (pendingPos != null && actionGate.waiting(client.world.getBlockState(pendingPos), System.currentTimeMillis())) return;
            if ((!flag("Place") || !place()) && (!flag("Glowstone") || !charge())) {
                if (flag("Explode")) explode();
            }
        } finally {
            if (!busy && restoreOrigin != -1) KothPvpInventory.select(client,restoreOrigin);
            restoreOrigin=-1;
        }
    }
    private int origin() { return restoreOrigin != -1 ? restoreOrigin : KothPvpInventory.selected(client); }
    private void interact(BlockHitResult hit, BlockPos affected) {
        // The delay can be shorter than the server round trip. Do not resend the
        // same action against an unchanged block state on every other tick.
        pendingPos=affected;
        actionGate.sent(client.world.getBlockState(affected),System.currentTimeMillis());
        busy=true;
        KothPvpCrystalActions.place(client,hit,KothPvpCrystalEvents::recordInteraction);
    }
    private boolean place() {
        String binding = value("Place Bind").getAsString();int key = KothKeyChord.key(binding); if (key == -1) return false;
        if (!KothKeyChord.held(KothKeyChord.mask(binding)) || !bindPressed.test(key)) { pressed=false;return false; }
        if (!pressed) settings.notices.add("anchor-place","Anchor Macro is placing an anchor.",true);
        if (pressed || !(client.crosshairTarget instanceof BlockHitResult hit)) return false;
        boolean uncharged = KothPvpInventory.is(client,hit.getBlockPos(),"respawn_anchor") && KothPvpInventory.charges(client,hit.getBlockPos())==0;
        if (!KothPvpInventory.usable(client,hit.getBlockPos()) && !uncharged) return false;
        int silent=-1;
        switch (choice("Place Swap")) {
            case "None" -> { if (uncharged && !KothPvpInventory.held(client,"glowstone")) return false; if (!KothPvpInventory.held(client,"respawn_anchor")) return false; }
            case "Swap" -> { if (flag("Place Swap Back")) restorePlace=origin(); if (!KothPvpInventory.switchTo(client,uncharged?"glowstone":"respawn_anchor")) { restorePlace=-1; return false; } }
            case "Silent" -> { silent=origin(); if (!KothPvpInventory.switchTo(client,uncharged?"glowstone":"respawn_anchor")) { restorePlace=-1; return false; } }
        }
        if (!uncharged) placedWithBind.add(KothPvpInventory.is(client,hit.getBlockPos(),"fire") || KothPvpInventory.is(client,hit.getBlockPos(),"short_grass") ? hit.getBlockPos() : KothPvpInventory.offset(hit));
        interact(hit,uncharged?hit.getBlockPos():KothPvpInventory.is(client,hit.getBlockPos(),"fire") || KothPvpInventory.is(client,hit.getBlockPos(),"short_grass")?hit.getBlockPos():KothPvpInventory.offset(hit)); if (silent!=-1) pendingSilent=silent; pressed=true;return true;
    }
    private boolean charge() {
        if (!(client.crosshairTarget instanceof BlockHitResult hit)) return false;
        var pos=hit.getBlockPos();
        if (client.player.isSneaking() || !KothPvpInventory.is(client,pos,"respawn_anchor")
            || flag("Only Own Anchors") && !owned.contains(pos) || KothPvpInventory.charges(client,pos)!=0
            || flag("Only On Place Bind") && !placedWithBind.contains(pos)) return false;
        int silent=-1;
        switch (choice("Glowstone Swap")) {
            case "None" -> { if (!KothPvpInventory.held(client,"glowstone")) return false; }
            case "Swap" -> { if (flag("Glowstone Swap Back")) restoreCharge=origin(); if (!KothPvpInventory.switchTo(client,"glowstone")) { restoreCharge=-1; return false; } }
            case "Silent" -> { silent=origin(); if (!KothPvpInventory.switchTo(client,"glowstone")) { restoreCharge=-1; return false; } }
        }
        interact(hit,pos);if (silent!=-1) pendingSilent=silent;return true;
    }
    private void explode() {
        if (!(client.crosshairTarget instanceof BlockHitResult hit)) return;
        var pos=hit.getBlockPos();
        if (client.player.isSneaking() || !KothPvpInventory.is(client,pos,"respawn_anchor")
            || flag("Only Own Anchors") && !owned.contains(pos) || KothPvpInventory.charges(client,pos)==0) return;
        int silent=-1,slot=(int)number("Explode Slot")-1;
        switch (choice("Explode Swap")) {
            case "None" -> { if (KothPvpInventory.selected(client)!=slot) return; }
            case "Swap" -> { if (flag("Explode Swap Back")) restoreExplode=origin(); KothPvpInventory.select(client,slot); }
            case "Silent" -> { silent=origin();KothPvpInventory.select(client,slot); }
        }
        interact(hit,pos);if (silent!=-1) pendingSilent=silent;
    }
    @Override public void outbound(Packet<?> packet) {
        if (!(packet instanceof PlayerInteractBlockC2SPacket use)) return;
        var stack=use.getHand()==Hand.MAIN_HAND?client.player.getMainHandStack():client.player.getOffHandStack();
        if (!stack.isOf(KothPvpInventory.item("respawn_anchor"))) return;
        var hit=use.getBlockHitResult();var offset=KothPvpInventory.offset(hit);
        if (!flag("Only Own Anchors") || owned.contains(offset)) return;
        owned.add(KothPvpInventory.is(client,hit.getBlockPos(),"respawn_anchor") || KothPvpInventory.is(client,hit.getBlockPos(),"fire") || KothPvpInventory.is(client,hit.getBlockPos(),"short_grass") ? hit.getBlockPos() : offset);
    }
    @Override public void inbound(Packet<?> packet) {
        if (packet instanceof BlockUpdateS2CPacket update && update.getState()!=null && update.getState().getBlock()!=KothPvpInventory.block("respawn_anchor")) {
            owned.remove(update.getPos());placedWithBind.remove(update.getPos());
        }
    }
}
