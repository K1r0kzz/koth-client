package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.render.BlockCullingEvent;
import dev.koth.combatengine.client.event.render.BlockLightingEvent;
import dev.koth.combatengine.client.event.render.BlockRenderSeedEvent;
import dev.koth.combatengine.client.event.render.BlockRenderTypeEvent;
import dev.koth.combatengine.client.event.render.FluidRenderEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.settings.specialized.XrayBlockItemListSetting;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;

public class Xray extends Module {
   private static final Direction[] NEIGHBORS = Direction.values();
   private volatile Set<Block> selectedBlocks;
   private ThreadLocal<Boolean> currentBlockExposed;
   private boolean savedChunkCullingEnabled;
   private static final List<RegistryEntryGroup<Item>> ORE_GROUPS = List.of(
      oreGroup("Diamond", ItemTags.DIAMOND_ORES),
      oreGroup("Gold", ItemTags.GOLD_ORES),
      oreGroup("Iron", ItemTags.IRON_ORES),
      oreGroup("Emerald", ItemTags.EMERALD_ORES),
      oreGroup("Redstone", ItemTags.REDSTONE_ORES),
      oreGroup("Lapis", ItemTags.LAPIS_ORES),
      oreGroup("Coal", ItemTags.COAL_ORES),
      oreGroup("Copper", ItemTags.COPPER_ORES)
   );
   private static final Item[] DEFAULT_ITEMS = new Item[]{
      Items.DIAMOND_ORE,
      Items.DEEPSLATE_DIAMOND_ORE,
      Items.ANCIENT_DEBRIS,
      Items.GOLD_ORE,
      Items.DEEPSLATE_GOLD_ORE,
      Items.NETHER_GOLD_ORE,
      Items.IRON_ORE,
      Items.DEEPSLATE_IRON_ORE,
      Items.EMERALD_ORE,
      Items.DEEPSLATE_EMERALD_ORE,
      Items.REDSTONE_ORE,
      Items.DEEPSLATE_REDSTONE_ORE,
      Items.LAPIS_ORE,
      Items.DEEPSLATE_LAPIS_ORE,
      Items.COAL_ORE,
      Items.DEEPSLATE_COAL_ORE,
      Items.COPPER_ORE,
      Items.DEEPSLATE_COPPER_ORE,
      Items.NETHER_QUARTZ_ORE
   };
   public static BooleanSetting throughLiquids;
   public static BooleanSetting exposedToAir;
   public static ItemListSetting blocks = new XrayBlockItemListSetting(CatalogText.literal("Blocks"));

   public Xray() {
      super(new ModuleInfo(CatalogText.literal("Xray"), CatalogText.literal("Renders blocks through walls"), ModuleCategory.RENDER));
   }

   @Override
   public void postInitialize() {
      this.selectedBlocks = Collections.emptySet();
      this.currentBlockExposed = ThreadLocal.withInitial(() -> false);
      this.savedChunkCullingEnabled = true;
      blocks.onChange(this::onSelectedBlocksChanged);
      throughLiquids.onChange(this::reloadIfEnabled);
      exposedToAir.onChange(this::reloadIfEnabled);
   }

   @Override
   public void onEnable() {
      this.rebuildSelectedBlocks();
      this.savedChunkCullingEnabled = Objects.requireNonNull(client, "object reference is null").chunkCullingEnabled;
      Objects.requireNonNull(client, "object reference is null").chunkCullingEnabled = false;
      super.onEnable();
      MinecraftRenderState.reloadWorldRenderer(client);
   }

   @Override
   public void onDisable() {
      super.onDisable();
      Objects.requireNonNull(client, "object reference is null").chunkCullingEnabled = this.savedChunkCullingEnabled;
      MinecraftRenderState.reloadWorldRenderer(client);
   }

   @Subscribe
   public void onBlockRenderType(BlockRenderTypeEvent event) {
      if (!this.isSelectedBlock(event.block)) {
         event.cancel();
      }
   }

   @Subscribe
   public void onBlockLighting(BlockLightingEvent event) {
      event.fullBrightness = true;
   }

   @Subscribe
   public void onBlockRenderSeed(BlockRenderSeedEvent event) {
      this.currentBlockExposed.set(false);
      if (exposedToAir.getValue() && this.isSelectedBlock(event.state.getBlock())) {
         this.currentBlockExposed.set(this.hasExposedFace(event.state, event.position));
      }
   }

   @Subscribe
   public void onBlockCulling(BlockCullingEvent event) {
      if (!exposedToAir.getValue() || this.currentBlockExposed.get()) {
         event.cancel();
      }
   }

   @Subscribe
   public void onFluidRender(FluidRenderEvent event) {
      if (throughLiquids.getValue()) {
         event.cancel();
      }
   }

   private static RegistryEntryGroup<Item> oreGroup(String label, TagKey<Item> tag) {
      return new RegistryEntryGroup<>(Concat.strings(label), item -> new ItemStack(item).isIn(tag));
   }

   private void rebuildSelectedBlocks() {
      initializeFreecamState();
      Set<Block> selected = new HashSet<>();

      for (Block block : Registries.BLOCK) {
         if (blocks.isEntrySelected(block.asItem())) {
            selected.add(block);
         }
      }

      this.selectedBlocks = Collections.unmodifiableSet(selected);
   }

   private boolean hasExposedFace(BlockState state, BlockPos position) {
      initializeFreecamState();
      ClientWorld world = client.world;
      if (world == null) {
         return false;
      } else {
         Mutable neighbor = new Mutable();

         for (Direction side : NEIGHBORS) {
            if (Block.shouldDrawSide(state, world.getBlockState(neighbor.set(position, side)), side)) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean isSelectedBlock(Block block) {
      return this.selectedBlocks.contains(block);
   }

   private void onSelectedBlocksChanged() {
      this.rebuildSelectedBlocks();
      this.reloadIfEnabled();
   }

   private void reloadIfEnabled() {
      if (this.isEnabled()) {
         MinecraftRenderState.reloadWorldRenderer(client);
      }
   }

   private static void initializeFreecamState() {
      try {
         Class.forName(Freecam.class.getName(), true, Freecam.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static Item[] getDefaultItems() {
      return DEFAULT_ITEMS;
   }

   public static List<RegistryEntryGroup<Item>> getOreGroups() {
      return ORE_GROUPS;
   }
}
