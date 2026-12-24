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
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.block.ShapeContext;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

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
    /** Player age of the last click: an attack after it in the same tick is out of order (Grim PacketOrderI, MultiActionsF). */
    private static int clickAge=-1;
    /** Your attack is dropped in a tick the macro already clicked in, like Double Anchor does. */
    public static boolean clickedThisTick() { var player=net.minecraft.client.MinecraftClient.getInstance().player; return player!=null && player.age==clickAge; }
    // Repeat While Held works one anchor at a time, the way cjjm does it by hand, one action a tick:
    // anchor slot, place, glowstone and charge, totem slot and explode,
    // anchor slot again while the server removes it. cyclePos is that anchor, cycleStage how far it got.
    private static final int NONE=0, PLACED=1, CHARGED=2, EXPLODED=3;
    private BlockPos cyclePos;
    private int cycleStage=NONE, cycleOrigin=-1;
    private long cycleTime;
    private boolean anchorTaken;
    // reach() turned the camera (or an entity is in the way): the click goes next tick, nothing else to do now.
    private boolean waiting;
    public KothPvpAnchor(KothSettings settings,KothCatalog.Entry entry) { this(settings,entry,null); }
    public KothPvpAnchor(KothSettings settings,KothCatalog.Entry entry,java.util.function.IntPredicate input) {
        super(settings,entry);bindPressed=input==null?key->KothPvpInventory.pressed(client,key):input;
    }
    @Override public void worldChanged() { clickAge=-1; owned.clear(); placedWithBind.clear(); pressed=false; busy=false; restorePlace=restoreCharge=restoreExplode=restoreOrigin=pendingSilent=-1; pendingPos=null; cyclePos=null; cycleStage=NONE; cycleOrigin=-1; anchorTaken=false; actionGate.clear(); }
    @Override public void tick19() {
        // Auto Mace hits in this tick: the macro waits one tick, so neither its click nor a slot change spoils the hit.
        if (dev.koth.module.mace.AutoMace.hitsThisTick()) return;
        if (pendingSilent != -1) { KothPvpInventory.select(client,pendingSilent); pendingSilent=-1; }
        // Anchor Aura is working on the same key: two modules clicking the same anchor would spoil each other.
        if (dev.koth.combatengine.client.modules.impl.combat.AutoAnchor.wantsHands()) return;
        // Double Anchor charges and explodes its own anchors: exploding one of them here would break its sequence.
        if (DoubleAnchor.sequenceActive()) return;
        if (!interactive() || KothPvpCombat.crystalSequenceActive() || KothPvpCrystalEvents.interactionBlocked() || !delayReady()) return;
        if (flag("Only Own Anchors")) owned.removeIf(pos -> !KothPvpInventory.is(client,pos,"respawn_anchor"));
        restartAndReroll("Delay");
        // Carry the original slot through adjacent steps instead of briefly selecting it
        // between place/charge/explode. If no next step is possible, restore it now.
        restoreOrigin = restorePlace != -1 ? restorePlace : restoreCharge != -1 ? restoreCharge : restoreExplode;
        restorePlace=restoreCharge=restoreExplode=-1;
        busy=false;
        try {
            // An anchor already started is finished even if the key was only tapped: never leave it uncharged.
            if (repeating() || cyclePos != null && flag("Repeat While Held")) { repeatCycle(); return; }
            // Key let go: back to the slot from before the hold.
            if (cycleOrigin != -1) { if (flag("Place Swap Back")) KothPvpInventory.select(client,cycleOrigin); cycleOrigin=-1; }
            cyclePos=null; cycleStage=NONE;
            if (pendingPos != null && actionGate.waiting(client.world.getBlockState(pendingPos), System.currentTimeMillis())) return;
            if ((!flag("Place") || !place()) && (!flag("Glowstone") || !charge())) {
                if (flag("Explode")) explode();
            }
        } finally {
            if (!busy && restoreOrigin != -1) KothPvpInventory.select(client,restoreOrigin);
            restoreOrigin=-1;
        }
    }
    private boolean repeating() {
        if (!flag("Repeat While Held")) return false;
        String binding = value("Place Bind").getAsString(); int key = KothKeyChord.key(binding);
        return key != -1 && KothKeyChord.held(KothKeyChord.mask(binding)) && bindPressed.test(key);
    }
    /** One action a tick on one anchor, in cjjm's order. See the fields above. */
    private void repeatCycle() {
        busy=true; // the slot is kept until the key is let go
        if (restoreOrigin != -1 && cycleOrigin == -1) cycleOrigin=restoreOrigin;
        restoreOrigin=-1;
        if (!pressed) { settings.notices.add("anchor-place","Anchor Macro is placing anchors while the key is held.",true); pressed=true; }
        long now=System.currentTimeMillis();
        if (cyclePos != null) {
            var state=client.world.getBlockState(cyclePos);
            boolean anchor=state.getBlock()==KothPvpInventory.block("respawn_anchor");
            int charges=anchor?KothPvpInventory.charges(client,cyclePos):0;
            // Nothing moved on this anchor for a second (out of reach, rejected, lag): let it go instead of hanging on it.
            // If it is still there under the crosshair, the next placement picks it up again where it is.
            if (cycleStage != EXPLODED && now-cycleTime>1000) { cyclePos=null; cycleStage=NONE; }
            else switch (cycleStage) {
                case PLACED -> {
                    if (!anchor) { if (now-cycleTime>750) cyclePos=null; return; }
                    if (charges>0) { stage(CHARGED,now); return; }
                    BlockHitResult hit=reach(cyclePos,null,false,anchorPoints(cyclePos)); if (hit==null) return;
                    // Glowstone swap and click in the same tick, one tick after the place.
                    if (!swap("Glowstone Swap","glowstone",-1)) return;
                    send(hit); stage(CHARGED,now); return;
                }
                case CHARGED -> {
                    if (!anchor) { cyclePos=null; break; }
                    if (charges==0) return;
                    BlockHitResult hit=reach(cyclePos,null,false,anchorPoints(cyclePos)); if (hit==null) return;
                    int slot=explodeSlot(); if (slot==-1) return;
                    // Totem slot and click in the same tick.
                    if (!swap("Explode Swap",null,slot)) return;
                    send(hit); stage(EXPLODED,now); anchorTaken=false; return;
                }
                case EXPLODED -> {
                    // The server has not removed it yet. The tick after the explosion the anchor goes back in hand,
                    // so the next one is placed the tick this one is gone.
                    if (anchor && now-cycleTime<750) {
                        if (!anchorTaken && repeating() && "Swap".equals(choice("Place Swap"))) { KothPvpInventory.switchTo(client,"respawn_anchor"); anchorTaken=true; }
                        return;
                    }
                    cyclePos=null;
                }
                default -> cyclePos=null;
            }
            if (cyclePos != null) return;
        }
        cycleStage=NONE;
        if (!flag("Place") || !repeating()) return;
        // Only start an anchor that can be charged and exploded right after, never leave uncharged ones behind.
        if (KothPvpInventory.find(client,"respawn_anchor")==-1 || flag("Glowstone") && KothPvpInventory.find(client,"glowstone")==-1) return;
        if (cycleOrigin == -1) cycleOrigin=KothPvpInventory.selected(client);
        BlockHitResult hit=aim(null); if (hit==null) return;
        BlockPos target=hit.getBlockPos();
        if (KothPvpInventory.is(client,target,"respawn_anchor")) {
            // An anchor already under the crosshair: carry on from where it is.
            start(target.toImmutable());
            stage(KothPvpInventory.charges(client,target)==0?PLACED:CHARGED,now);
            return;
        }
        if (!KothPvpInventory.usable(client,target)) return;
        BlockPos place=KothPvpInventory.is(client,target,"fire") || KothPvpInventory.is(client,target,"short_grass")?target:KothPvpInventory.offset(hit);
        if (!client.world.getBlockState(place).isReplaceable()
            || !client.world.canPlace(KothPvpInventory.block("respawn_anchor").getDefaultState(),place,ShapeContext.absent())) return;
        // cjjm takes the anchor slot a tick before he places it.
        if (!KothPvpInventory.held(client,"respawn_anchor") && "Swap".equals(choice("Place Swap"))) { KothPvpInventory.switchTo(client,"respawn_anchor"); return; }
        if (!swap("Place Swap","respawn_anchor",-1)) return;
        send(hit); start(place.toImmutable()); stage(PLACED,now);
    }
    private void stage(int stage,long now) { cycleStage=stage; cycleTime=now; }
    private void start(BlockPos pos) { cyclePos=pos; }
    /** What the crosshair hits this tick, as vanilla would see it: a block within reach, and no entity in front of it. */
    private BlockHitResult aim(BlockPos want) {
        if (client.crosshairTarget instanceof EntityHitResult) return null;
        BlockHitResult hit=ray(client.player.getYaw(),client.player.getPitch());
        if (hit==null || want!=null && !hit.getBlockPos().equals(want)) return null;
        return hit;
    }
    private BlockHitResult ray(float yaw,float pitch) {
        var eye=client.player.getEyePos();
        var end=eye.add(Vec3d.fromPolar(pitch,yaw).multiply(client.player.getBlockInteractionRange()));
        var hit=client.world.raycast(new RaycastContext(eye,end,RaycastContext.ShapeType.OUTLINE,RaycastContext.FluidHandling.NONE,client.player));
        return hit.getType()==HitResult.Type.BLOCK?hit:null;
    }
    /**
     * The hit on want (on side, when given) from where the camera points. Otherwise, with Turn Camera on (or turn), turns the
     * camera toward the first point that reaches it and returns null with waiting set: the click goes out next tick,
     * after the movement packet has told the server about the new rotation. Null without waiting: it cannot be reached.
     */
    private BlockHitResult reach(BlockPos want,Direction side,boolean turn,Vec3d... points) {
        waiting=false;
        BlockHitResult hit=ray(client.player.getYaw(),client.player.getPitch());
        if (hit!=null && hit.getBlockPos().equals(want) && (side==null || hit.getSide()==side)) {
            // Someone in front of it: a real click would hit them, so wait for them to move.
            if (client.crosshairTarget instanceof EntityHitResult) { waiting=true; return null; }
            return hit;
        }
        if (!turn && !flag("Turn Camera")) return null;
        var eye=client.player.getEyePos(); float yaw0=client.player.getYaw();
        for (Vec3d point : points) {
            Vec3d d=point.subtract(eye);
            float yaw=yaw0+MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(d.z,d.x))-90f-yaw0);
            float pitch=MathHelper.clamp((float)-Math.toDegrees(Math.atan2(d.y,Math.sqrt(d.x*d.x+d.z*d.z))),-90f,90f);
            BlockHitResult test=ray(yaw,pitch);
            if (test==null || !test.getBlockPos().equals(want) || side!=null && test.getSide()!=side) continue;
            client.player.setYaw(yaw); client.player.setPitch(pitch); waiting=true; return null;
        }
        return null;
    }
    /** Top of the anchor first, as cjjm clicks it over the glowstone block, then its middle. */
    private static Vec3d[] anchorPoints(BlockPos pos) {
        Vec3d c=pos.toCenterPos();
        return new Vec3d[]{c.add(0,0.45,0),c.add(0,0.25,0),c};
    }
    /** Explode Slot, unless it holds glowstone or an anchor (that click would charge or place): then the totem. */
    private int explodeSlot() {
        int slot=(int)number("Explode Slot")-1;
        var stack=client.player.getInventory().getStack(slot);
        if (!stack.isOf(KothPvpInventory.item("glowstone")) && !stack.isOf(KothPvpInventory.item("respawn_anchor"))) return slot;
        return KothPvpInventory.find(client,"totem_of_undying");
    }
    /** Selects the item or slot for one step the way the step's swap setting says. False when the item is missing. */
    private boolean swap(String setting,String item,int slot) {
        if (cycleOrigin == -1) cycleOrigin=KothPvpInventory.selected(client);
        switch (choice(setting)) {
            case "None" -> { return item!=null?KothPvpInventory.held(client,item):KothPvpInventory.selected(client)==slot; }
            case "Silent" -> { pendingSilent=cycleOrigin; }
            default -> {}
        }
        if (item==null) { KothPvpInventory.select(client,slot); return true; }
        return KothPvpInventory.switchTo(client,item);
    }
    private void send(BlockHitResult hit) {
        clickAge=client.player.age;
        KothPvpCrystalActions.place(client,hit,KothPvpCrystalEvents::recordInteraction);
    }
    private int origin() { return restoreOrigin != -1 ? restoreOrigin : KothPvpInventory.selected(client); }
    private void interact(BlockHitResult hit, BlockPos affected) {
        // The delay can be shorter than the server round trip. Do not resend the
        // same action against an unchanged block state on every other tick.
        pendingPos=affected;
        actionGate.sent(client.world.getBlockState(affected),System.currentTimeMillis());
        busy=true;
        clickAge=client.player.age;
        KothPvpCrystalActions.place(client,hit,KothPvpCrystalEvents::recordInteraction);
    }
    private boolean place() {
        String binding = value("Place Bind").getAsString();int key = KothKeyChord.key(binding); if (key == -1) return false;
        if (!KothKeyChord.held(KothKeyChord.mask(binding)) || !bindPressed.test(key)) { pressed=false;return false; }
        if (!pressed) settings.notices.add("anchor-place","Anchor Macro is placing an anchor.",true);
        if (pressed || !(client.crosshairTarget instanceof BlockHitResult hit)) return false;
        // A charged anchor is exploded by explode(), on the totem slot. Clicking it with an anchor in hand would blow it up.
        if (KothPvpInventory.is(client,hit.getBlockPos(),"respawn_anchor") && KothPvpInventory.charges(client,hit.getBlockPos())>0) return false;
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
