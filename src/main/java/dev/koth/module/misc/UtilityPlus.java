package dev.koth.module.misc;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.module.mace.EngineRotations;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.block.FallingBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.slf4j.LoggerFactory;

/**
 * Batch 3 utility modules. Actions go through vanilla paths (doItemUse / interactBlock / clickSlot / chat) at the start
 * of the client tick; aiming goes through the combat engine's silent rotations ({@link EngineRotations}).
 */
public final class UtilityPlus {
    private UtilityPlus() {}

    static final SlotLock SLOT_LOCK = new SlotLock();
    static final ParticleEsp PARTICLE_ESP = new ParticleEsp();
    private static final List<PortModule> ALL = List.of(new PillarUp(), new AutoGG(), new HotbarPresets(), new AutoFish(),
        SLOT_LOCK, new AutoTrade(), new AutoArmor(), new AntiEnderman(), new ArmorEsp(), PARTICLE_ESP);

    public static void register(Consumer<PortModule> register) { ALL.forEach(register); }

    /** Read by the drop mixin: true cancels dropping the selected hotbar item. */
    public static boolean blockDrop() {
        try { return SLOT_LOCK.isEnabled() && SLOT_LOCK.blocks(); } catch (RuntimeException error) { return false; }
    }
    /** Read by the particle mixin for every client particle. */
    public static void particle(ParticleEffect effect, double x, double y, double z) {
        if (PARTICLE_ESP.listening) {
            try { PARTICLE_ESP.clientParticle(effect, x, y, z); } catch (RuntimeException ignored) {}
        }
    }

    // ---- helpers ------------------------------------------------------------------------------------------------

    private static boolean usable() {
        var mc = MinecraftClient.getInstance();
        return mc.player != null && mc.world != null && mc.interactionManager != null && !mc.player.isSpectator();
    }
    private static boolean jumpHeld() {
        var mc = MinecraftClient.getInstance();
        return mc.currentScreen == null && mc.options.jumpKey.isPressed();
    }
    private static String id(ItemStack stack) { return Registries.ITEM.getId(stack.getItem()).toString(); }
    /** Player screen handler slot id of a player inventory index (hotbar 0-8 are handler slots 36-44). */
    private static int handlerSlot(int index) { return index < 9 ? 36 + index : index; }
    private static void click(int syncId, int slot, int button, SlotActionType type) {
        var mc = MinecraftClient.getInstance();
        mc.interactionManager.clickSlot(syncId, slot, button, type, mc.player);
    }

    // ---- Pillar Up ----------------------------------------------------------------------------------------------

    /** Jumps and places a block under your feet at the top of each jump, over and over: a fast straight tower. */
    static final class PillarUp extends PortModule {
        private int previous = -1;
        PillarUp() { super("Pillar Up"); }
        @Override public void onEnable() { previous = -1; }
        @Override public void onDisable() { restore(); }
        private void restore() {
            if (previous >= 0 && usable()) Inv.select(previous);
            previous = -1;
        }
        @Override public void onTickHead() {
            if (!usable() || mc.currentScreen != null || mc.player.hasVehicle() || mc.player.getAbilities().flying) { restore(); return; }
            if (bool("Only While Holding Jump") && !jumpHeld()) { restore(); return; }
            var player = mc.player;
            Integer slot = blockSlot();
            if (slot == null) return;
            Vec3d velocity = player.getVelocity();
            if (bool("Stop Moving")) player.setVelocity(0, velocity.y, 0);
            if (player.isOnGround()) {
                if (!jumpHeld()) player.jump();
                return;
            }
            Vec3d pos = player.getEntityPos();
            BlockPos below = BlockPos.ofFloored(pos.x, pos.y, pos.z).down();
            BlockPos support = below.down();
            if (!mc.world.getBlockState(below).isReplaceable()) return;
            if (mc.world.getBlockState(support).isReplaceable()) return;
            if (!mc.world.getBlockState(support).isSideSolidFullSquare(mc.world, support, Direction.UP)) return;
            if (bool("Place At Peak") && velocity.y > 0.1) return;
            if (bool("Switch Back") && previous < 0 && Inv.selected() != slot) previous = Inv.selected();
            Inv.select(slot);
            if (bool("Silent Aim")) EngineRotations.aim(player.getYaw(), 90.0F);
            else player.setPitch(90.0F);
            Vec3d face = new Vec3d(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5);
            EngineRotations.useOn(new BlockHitResult(face, Direction.UP, support, false));
            if (bool("Fast Mode") && !mc.world.getBlockState(below).isReplaceable()) player.setVelocity(player.getVelocity().x, 0.42, player.getVelocity().z);
        }
        /** Hotbar slot of a full, non-falling block (the held one first). */
        private Integer blockSlot() {
            var inventory = mc.player.getInventory();
            int selected = Inv.selected();
            if (placeable(inventory.getStack(selected))) return selected;
            for (int slot = 0; slot <= 8; slot++) if (placeable(inventory.getStack(slot))) return slot;
            return null;
        }
        private boolean placeable(ItemStack stack) {
            if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return false;
            var block = item.getBlock();
            return !(block instanceof FallingBlock) && block.getDefaultState().isFullCube(mc.world, BlockPos.ORIGIN);
        }
    }

    // ---- Auto GG ------------------------------------------------------------------------------------------------

    /** Says gg in chat when a player you fought dies. */
    static final class AutoGG extends PortModule {
        private final Map<Integer, Long> hits = new HashMap<>();
        private String pending;
        private int wait;
        private long lastSent;
        AutoGG() { super("Auto GG"); }
        @Override public void onEnable() { hits.clear(); pending = null; }
        @Override public boolean onAttackEntity(Entity target) {
            if (target instanceof PlayerEntity && target != mc.player) hits.put(target.getId(), System.currentTimeMillis());
            return false;
        }
        @Override public void onEntityStatus(LivingEntity entity, byte status) {
            if (status != 3 || !(entity instanceof PlayerEntity player) || player == mc.player) return;
            Long hit = hits.remove(player.getId());
            long now = System.currentTimeMillis();
            if (hit == null || now - hit > num("Fight Window") * 1000L || now - lastSent < 3000L) return;
            String message = mode("Message");
            if (bool("Include Name")) message += " " + player.getName().getString();
            pending = message;
            wait = integer("Delay");
        }
        @Override public void onTickHead() {
            if (pending == null || !usable()) return;
            if (wait-- > 0) return;
            mc.player.networkHandler.sendChatMessage(pending);
            lastSent = System.currentTimeMillis();
            pending = null;
        }
    }

    // ---- Hotbar Presets -----------------------------------------------------------------------------------------

    /** Saves your hotbar layout to a key and puts it back with another key, one vanilla slot swap at a time. */
    static final class HotbarPresets extends PortModule {
        private static final Gson GSON = new Gson();
        private JsonObject presets;
        private String[] loading;
        private int loadingNumber, wait;
        HotbarPresets() { super("Hotbar Presets"); }
        private Path file() { return mc.runDirectory.toPath().resolve("config").resolve("kothclient").resolve("hotbar-presets.json"); }
        private JsonObject presets() {
            if (presets != null) return presets;
            try {
                Path file = file();
                presets = Files.exists(file) ? GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class) : new JsonObject();
            } catch (Exception error) { presets = new JsonObject(); }
            if (presets == null) presets = new JsonObject();
            return presets;
        }
        private void store() {
            try {
                Path file = file();
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(presets()), StandardCharsets.UTF_8);
            } catch (Exception error) { LoggerFactory.getLogger("KOTH").warn("Could not save hotbar presets", error); }
        }
        @Override public void onEnable() { loading = null; }
        @Override public void onKey(int key, int action) {
            if (action != 1 || key < 0 || !usable() || mc.currentScreen != null) return;
            if (key == key("Save Key")) save(mode("Save To"));
            else if (key == key("Load 1 Key")) load(1);
            else if (key == key("Load 2 Key")) load(2);
            else if (key == key("Load 3 Key")) load(3);
        }
        private void save(String number) {
            var array = new JsonArray();
            for (int slot = 0; slot <= 8; slot++) array.add(id(mc.player.getInventory().getStack(slot)));
            presets().add(number, array);
            store();
            notice("Hotbar saved to preset " + number);
        }
        private void load(int number) {
            var array = presets().getAsJsonArray(String.valueOf(number));
            if (array == null || array.size() != 9) { notice("Preset " + number + " is empty"); return; }
            loading = new String[9];
            for (int slot = 0; slot < 9; slot++) loading[slot] = array.get(slot).getAsString();
            loadingNumber = number;
            wait = 0;
        }
        @Override public void onTickHead() {
            if (loading == null || !usable()) return;
            if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
            if (wait-- > 0) return;
            var inventory = mc.player.getInventory();
            for (int slot = 0; slot < 9; slot++) {
                String want = loading[slot];
                if (want.equals("minecraft:air") || id(inventory.getStack(slot)).equals(want)) continue;
                int source = -1;
                for (int index = 9; index <= 35 && source < 0; index++) if (id(inventory.getStack(index)).equals(want)) source = index;
                for (int index = 0; index <= 8 && source < 0; index++)
                    if (index != slot && id(inventory.getStack(index)).equals(want) && !loading[index].equals(want)) source = index;
                if (source < 0) continue;
                click(mc.player.playerScreenHandler.syncId, handlerSlot(source), slot, SlotActionType.SWAP);
                wait = integer("Delay");
                return;
            }
            notice("Hotbar preset " + loadingNumber + " loaded");
            loading = null;
        }
    }

    // ---- Auto Fish ----------------------------------------------------------------------------------------------

    /** Reels in when a fish bites (the bobber splash sound) and casts again. */
    static final class AutoFish extends PortModule {
        private int tick, reelAt = -1, castAt = -1;
        AutoFish() { super("Auto Fish"); }
        @Override public void onEnable() { reelAt = castAt = -1; }
        @Override public boolean onPacketIn(Packet<?> packet) {
            if (!mc.isOnThread() || !(packet instanceof PlaySoundS2CPacket sound) || mc.player == null) return false;
            var hook = mc.player.fishHook;
            if (hook == null || reelAt >= 0 || sound.getSound().value() != SoundEvents.ENTITY_FISHING_BOBBER_SPLASH) return false;
            if (hook.squaredDistanceTo(sound.getX(), sound.getY(), sound.getZ()) > 4.0) return false;
            reelAt = tick + integer("Reel Delay") + (int)(RANDOM.nextFloat() * (integer("Random Delay") + 1));
            return false;
        }
        @Override public void onTickHead() {
            tick++;
            if (!usable() || mc.currentScreen != null || !mc.player.getMainHandStack().isOf(Items.FISHING_ROD)) { reelAt = castAt = -1; return; }
            if (reelAt >= 0 && tick >= reelAt) {
                reelAt = -1;
                if (mc.player.fishHook != null) EngineRotations.useItem();
                castAt = tick + integer("Recast Delay") + (int)(RANDOM.nextFloat() * (integer("Random Delay") + 1));
                return;
            }
            if (castAt >= 0 && tick >= castAt) {
                castAt = -1;
                if (mc.player.fishHook == null) EngineRotations.useItem();
                return;
            }
            if (bool("Auto Cast") && reelAt < 0 && castAt < 0 && mc.player.fishHook == null) castAt = tick + integer("Recast Delay");
        }
    }

    // ---- Slot Lock ----------------------------------------------------------------------------------------------

    /** Stops you from dropping items from chosen hotbar slots, or makes you press drop twice. */
    static final class SlotLock extends PortModule {
        private long armed;
        private int armedSlot = -1;
        SlotLock() { super("Slot Lock"); }
        boolean blocks() {
            if (mc.player == null) return false;
            int slot = Inv.selected();
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isEmpty()) return false;
            boolean locked = multi("Locked Slots", String.valueOf(slot + 1)) || bool("Lock Valuables") && valuable(stack);
            if (!locked) return false;
            if (is("Mode", "Block")) { notice("Slot " + (slot + 1) + " is locked"); return true; }
            long now = System.currentTimeMillis();
            if (armedSlot == slot && now - armed < 1000L) { armedSlot = -1; return false; }
            armed = now;
            armedSlot = slot;
            notice("Press drop again to drop " + stack.getName().getString());
            return true;
        }
        private static boolean valuable(ItemStack stack) {
            return stack.isOf(Items.TOTEM_OF_UNDYING) || stack.isOf(Items.ELYTRA) || stack.isOf(Items.MACE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
                || id(stack).contains("netherite") || stack.hasEnchantments();
        }
    }

    // ---- Auto Trade ---------------------------------------------------------------------------------------------

    /** With a villager's trade screen open, buys the trade you clicked again and again (vanilla trade select + shift click). */
    static final class AutoTrade extends PortModule {
        private int trade = -1, done, wait, empty;
        AutoTrade() { super("Auto Trade"); }
        @Override public void onEnable() { trade = -1; }
        @Override public boolean onPacketOut(Packet<?> packet) {
            if (packet instanceof SelectMerchantTradeC2SPacket select && select.getTradeId() != trade) {
                trade = select.getTradeId();
                done = 0;
                empty = 0;
            }
            return false;
        }
        @Override public void onTickHead() {
            if (!usable() || !(mc.player.currentScreenHandler instanceof MerchantScreenHandler handler)) { trade = -1; return; }
            if (trade < 0 || wait-- > 0) return;
            var offers = handler.getRecipes();
            if (trade >= offers.size()) return;
            int max = integer("Max Trades");
            if (offers.get(trade).isDisabled() || max > 0 && done >= max) { finish(offers.get(trade).isDisabled() ? "Trade is sold out" : "Done"); return; }
            if (!handler.getSlot(2).getStack().isEmpty()) {
                click(handler.syncId, 2, 0, SlotActionType.QUICK_MOVE);
                done++;
                empty = 0;
            } else {
                if (++empty > 3) { finish("Out of items to pay with"); return; }
                handler.setRecipeIndex(trade);
                handler.switchTo(trade);
                mc.player.networkHandler.sendPacket(new SelectMerchantTradeC2SPacket(trade));
            }
            wait = integer("Delay");
        }
        private void finish(String why) {
            notice(why + " (" + done + " trades)");
            trade = -1;
        }
    }

    // ---- Auto Armor ---------------------------------------------------------------------------------------------

    /** Puts on armor when a slot is empty (it broke) and, if you want, swaps a piece out just before it breaks. */
    static final class AutoArmor extends PortModule {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        private static final int[] ARMOR_SLOT = {5, 6, 7, 8};
        private int wait;
        AutoArmor() { super("Auto Armor"); }
        @Override public void onTickHead() {
            if (!usable() || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
            if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) return;
            if (wait-- > 0) return;
            float low = num("Break Percent");
            for (int piece = 0; piece < 4; piece++) {
                EquipmentSlot slot = SLOTS[piece];
                ItemStack worn = mc.player.getEquippedStack(slot);
                if (!worn.isEmpty() && (worn.isOf(Items.ELYTRA) || bound(worn))) continue;
                boolean replace = worn.isEmpty() || bool("Swap Before Break") && percent(worn) <= low;
                if (!replace) continue;
                int best = -1;
                int bestScore = worn.isEmpty() ? Integer.MIN_VALUE : -1;
                for (int index = 0; index <= 35; index++) {
                    ItemStack stack = mc.player.getInventory().getStack(index);
                    var equippable = stack.get(DataComponentTypes.EQUIPPABLE);
                    if (equippable == null || equippable.slot() != slot || stack.isOf(Items.ELYTRA)) continue;
                    if (stack.isDamageable() && percent(stack) <= low) continue;
                    int score = score(stack);
                    if (score > bestScore) { bestScore = score; best = index; }
                }
                if (best < 0) continue;
                int syncId = mc.player.playerScreenHandler.syncId, from = handlerSlot(best);
                if (worn.isEmpty()) click(syncId, from, 0, SlotActionType.QUICK_MOVE);
                else {
                    click(syncId, from, 0, SlotActionType.PICKUP);
                    click(syncId, ARMOR_SLOT[piece], 0, SlotActionType.PICKUP);
                    click(syncId, from, 0, SlotActionType.PICKUP);
                }
                wait = integer("Delay");
                return;
            }
        }
        private static boolean bound(ItemStack stack) { return EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.PREVENT_ARMOR_CHANGE); }
        private static float percent(ItemStack stack) {
            if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return 100;
            return 100.0F * (stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
        }
        private static int score(ItemStack stack) {
            String id = id(stack);
            int tier = id.contains("netherite") ? 6 : id.contains("diamond") ? 5 : id.contains("iron") ? 4 : id.contains("chainmail") || id.contains("turtle") ? 3
                : id.contains("golden") ? 2 : id.contains("leather") ? 1 : 0;
            return tier * 100000 + (stack.hasEnchantments() ? 50000 : 0) + (stack.getMaxDamage() - stack.getDamage());
        }
    }

    // ---- Anti Enderman ------------------------------------------------------------------------------------------

    /** Looks down server-side (silent, your camera stays) so endermen you look at never get angry. */
    static final class AntiEnderman extends PortModule {
        AntiEnderman() { super("Anti Enderman"); }
        @Override public void onTickHead() {
            if (!usable() || mc.player.getEquippedStack(EquipmentSlot.HEAD).isOf(Items.CARVED_PUMPKIN)) return;
            double range = num("Range");
            boolean always = is("Mode", "Always");
            Vec3d eye = mc.player.getEyePos(), look = mc.player.getRotationVec(1.0F).normalize();
            for (Entity entity : mc.world.getEntities()) {
                if (!(entity instanceof EndermanEntity enderman) || !enderman.isAlive() || mc.player.squaredDistanceTo(enderman) > range * range) continue;
                boolean danger = always;
                if (!danger) {
                    Vec3d toEyes = enderman.getEyePos().subtract(eye);
                    double distance = toEyes.length();
                    danger = distance > 1e-3 && look.dotProduct(toEyes.multiply(1.0 / distance)) > 1.0 - 0.025 / distance - 0.02
                        && mc.player.canSee(enderman);
                }
                if (danger) { EngineRotations.aim(mc.player.getYaw(), 90.0F); return; }
            }
        }
    }

    // ---- Armor ESP ----------------------------------------------------------------------------------------------

    /** Shows the armor and held items of nearby players above their heads, with durability bars. */
    static final class ArmorEsp extends PortModule {
        private static final EquipmentSlot[] ORDER = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};
        ArmorEsp() { super("Armor ESP"); }
        @Override public void onRenderHud(DrawContext context, float tickDelta) {
            if (!usable() || mc.options.hudHidden) return;
            double range = num("Range");
            float scale = num("Scale");
            boolean held = bool("Show Held Items"), durability = bool("Show Durability");
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player && !bool("Show Self") || player.isSpectator() || mc.player.squaredDistanceTo(player) > range * range) continue;
                if (player == mc.player && mc.options.getPerspective().isFirstPerson()) continue;
                List<ItemStack> items = new ArrayList<>();
                for (EquipmentSlot slot : ORDER) {
                    if (!held && (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)) continue;
                    ItemStack stack = player.getEquippedStack(slot);
                    if (!stack.isEmpty()) items.add(stack);
                }
                if (items.isEmpty()) continue;
                Vec3d head = player.getLerpedPos(tickDelta).add(0, player.getHeight() + 0.55, 0);
                Vec3d screen = Render3D.toScreen(head, tickDelta);
                if (screen == null) continue;
                float width = items.size() * 16.0F;
                var matrices = context.getMatrices();
                matrices.pushMatrix();
                matrices.translate((float)screen.x, (float)screen.y);
                matrices.scale(scale, scale);
                matrices.translate(-width / 2.0F, -18.0F);
                context.fill(-2, -2, (int)width + 2, 18, 0x66000000);
                for (int i = 0; i < items.size(); i++) {
                    context.drawItem(items.get(i), i * 16, 0);
                    if (durability) context.drawStackOverlay(mc.textRenderer, items.get(i), i * 16, 0);
                }
                matrices.popMatrix();
            }
        }
    }

    // ---- Particle ESP -------------------------------------------------------------------------------------------

    /**
     * Marks particle sources through walls for a few seconds: blocks other players break or are mining (server
     * packets), particles the server sends, and lava particles.
     */
    static final class ParticleEsp extends PortModule {
        private record Mark(Box box, int color, int until) {}
        private final List<Mark> marks = new ArrayList<>();
        private final Map<Long, Integer> lavaSeen = new HashMap<>();
        volatile boolean listening;
        private int tick;
        ParticleEsp() { super("Particle ESP"); }
        @Override public void onEnable() { synchronized (marks) { marks.clear(); } lavaSeen.clear(); }
        @Override public void onDisable() { listening = false; synchronized (marks) { marks.clear(); } }
        @Override public void onTickHead() {
            tick++;
            listening = usable() && bool("Lava");
            synchronized (marks) { marks.removeIf(mark -> mark.until < tick); }
        }
        private void add(Box box, int color) {
            synchronized (marks) {
                if (marks.size() > 1500) marks.remove(0);
                marks.add(new Mark(box, color, tick + integer("Duration")));
            }
        }
        @Override public boolean onPacketIn(Packet<?> packet) {
            if (!mc.isOnThread()) return false;
            if (packet instanceof WorldEventS2CPacket event && event.getEventId() == 2001 && bool("Block Break")) {
                add(new Box(event.getPos()), color("Break Color"));
            } else if (packet instanceof BlockBreakingProgressS2CPacket progress && bool("Mining")) {
                if (progress.getEntityId() == mc.player.getId()) return false;
                if (progress.getProgress() >= 0 && progress.getProgress() <= 9) {
                    BlockPos pos = progress.getPos();
                    double shrink = 0.5 - (progress.getProgress() + 1) * 0.05;
                    add(new Box(pos).contract(shrink), color("Mining Color"));
                }
            } else if (packet instanceof ParticleS2CPacket particle && bool("Server Particles")) {
                add(Box.of(new Vec3d(particle.getX(), particle.getY(), particle.getZ()), 0.25, 0.25, 0.25), color("Particle Color"));
            }
            return false;
        }
        void clientParticle(ParticleEffect effect, double x, double y, double z) {
            var type = effect.getType();
            if (type != ParticleTypes.LAVA && type != ParticleTypes.DRIPPING_LAVA && type != ParticleTypes.FALLING_LAVA && type != ParticleTypes.LANDING_LAVA) return;
            long key = BlockPos.asLong(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
            Integer last = lavaSeen.get(key);
            if (last != null && tick - last < 10) return;
            lavaSeen.put(key, tick);
            if (lavaSeen.size() > 4000) lavaSeen.clear();
            add(Box.of(new Vec3d(x, y, z), 0.3, 0.3, 0.3), color("Lava Color"));
        }
        @Override public void onRenderWorld(float tickDelta) {
            if (!usable()) return;
            double range = num("Range");
            Vec3d eye = mc.player.getEyePos();
            int duration = Math.max(1, integer("Duration"));
            synchronized (marks) {
                for (Iterator<Mark> it = marks.iterator(); it.hasNext(); ) {
                    Mark mark = it.next();
                    if (mark.box.getCenter().squaredDistanceTo(eye) > range * range) continue;
                    float fade = MathHelper.clamp((mark.until - tick) / (float)duration, 0.15F, 1.0F);
                    Render3D.box(mark.box, Render3D.alpha(mark.color, 0.25F * fade), Render3D.alpha(mark.color, fade));
                }
            }
        }
    }
}
