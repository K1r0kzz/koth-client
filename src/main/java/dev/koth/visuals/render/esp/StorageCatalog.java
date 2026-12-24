package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.setting.MultiSelectSetting;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.CopperChestBlock;
import net.minecraft.block.ShelfBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AbstractDonkeyEntity;
import net.minecraft.entity.vehicle.AbstractChestBoatEntity;
import net.minecraft.entity.vehicle.ChestMinecartEntity;
import net.minecraft.entity.vehicle.HopperMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import dev.koth.visuals.annotations.Nullable;

public final class StorageCatalog {
   public static final String CHESTS = "Chests";
   public static final String COOKING = "Cooking";
   public static final String REDSTONE = "Redstone";
   public static final String DECOR = "Decor";
   public static final String VEHICLES = "On the move";
   public static final List<StorageCatalog.Entry> ALL;
   @Nullable
   private static Map<Block, StorageCatalog.Entry> byBlock;

   private StorageCatalog() {
   }

   private static void block(
      List<StorageCatalog.Entry> entries,
      String id,
      String name,
      String text,
      int color,
      Supplier<ItemStack> icon,
      Predicate<Block> blocks,
      boolean byDefault,
      @Nullable String blockText
   ) {
      entries.add(new StorageCatalog.Entry(id, name, text, color, icon, blocks, null, byDefault, blockText, entries.size()));
   }

   private static void entity(
      List<StorageCatalog.Entry> entries,
      String id,
      String name,
      int color,
      Supplier<ItemStack> icon,
      Predicate<Entity> entities,
      boolean byDefault,
      @Nullable String text
   ) {
      entries.add(new StorageCatalog.Entry(id, name, "On the move", color, icon, null, entities, byDefault, text, entries.size()));
   }

   public static List<String> defaults() {
      return ALL.stream().filter(StorageCatalog.Entry::byDefault).map(StorageCatalog.Entry::id).toList();
   }

   @Nullable
   public static StorageCatalog.Entry of(Block block) {
      Map<Block, StorageCatalog.Entry> cache = byBlock;
      if (cache == null) {
         cache = new IdentityHashMap<>();

         for (Block otherBlock : Registries.BLOCK) {
            for (StorageCatalog.Entry entry : ALL) {
               if (entry.blocks() != null && entry.blocks().test(otherBlock)) {
                  cache.put(otherBlock, entry);
                  break;
               }
            }
         }

         byBlock = cache;
      }

      return cache.get(block);
   }

   @Nullable
   public static StorageCatalog.Entry of(Entity entity) {
      for (StorageCatalog.Entry entry : ALL) {
         if (entry.entities() != null && entry.entities().test(entity)) {
            return entry;
         }
      }

      return null;
   }

   public static boolean anyEntities(MultiSelectSetting storages) {
      for (StorageCatalog.Entry entry : ALL) {
         if (entry.entities() != null && storages.has(entry.id())) {
            return true;
         }
      }

      return false;
   }

   public static List<MultiSelectSetting.Option> choices() {
      ArrayList<MultiSelectSetting.Option> choices = new ArrayList<>(ALL.size());

      for (StorageCatalog.Entry entry : ALL) {
         choices.add(new MultiSelectSetting.Option(entry.id(), entry.name(), entry.icon(), entry.group(), entry.color(), entry.note(), false));
      }

      return choices;
   }

   public static int shulkerColor(Block block, int fallbackColor) {
      return block instanceof ShulkerBoxBlock shulkerBox && shulkerBox.getColor() != null ? shulkerBox.getColor().getEntityColor() & 16777215 : fallbackColor;
   }

   static {
      ArrayList entries = new ArrayList();
      block(entries, "chest", "Chest", "Chests", 16757852, () -> new ItemStack(Items.CHEST), block -> block == Blocks.CHEST, true, "Double chests as one");
      block(
         entries,
         "trapped_chest",
         "Trapped chest",
         "Chests",
         16740230,
         () -> new ItemStack(Items.TRAPPED_CHEST),
         block -> block == Blocks.TRAPPED_CHEST,
         true,
         null
      );
      block(
         entries,
         "copper_chest",
         "Copper chest",
         "Chests",
         15765855,
         () -> new ItemStack(Items.COPPER_CHEST),
         block -> block instanceof CopperChestBlock,
         true,
         "Every weathering, waxed too"
      );
      block(entries, "ender_chest", "Ender chest", "Chests", 12160255, () -> new ItemStack(Items.ENDER_CHEST), block -> block == Blocks.ENDER_CHEST, true, null);
      block(entries, "barrel", "Barrel", "Chests", 15319676, () -> new ItemStack(Items.BARREL), block -> block == Blocks.BARREL, true, null);
      block(
         entries,
         "shulker_box",
         "Shulker box",
         "Chests",
         13213938,
         () -> new ItemStack(Items.PURPLE_SHULKER_BOX),
         block -> block instanceof ShulkerBoxBlock,
         true,
         "Each in its own colour"
      );
      block(entries, "furnace", "Furnace", "Cooking", 16749672, () -> new ItemStack(Items.FURNACE), block -> block == Blocks.FURNACE, false, null);
      block(
         entries,
         "blast_furnace",
         "Blast furnace",
         "Cooking",
         16743786,
         () -> new ItemStack(Items.BLAST_FURNACE),
         block -> block == Blocks.BLAST_FURNACE,
         false,
         null
      );
      block(entries, "smoker", "Smoker", "Cooking", 14525567, () -> new ItemStack(Items.SMOKER), block -> block == Blocks.SMOKER, false, null);
      block(
         entries,
         "brewing_stand",
         "Brewing stand",
         "Cooking",
         16177267,
         () -> new ItemStack(Items.BREWING_STAND),
         block -> block == Blocks.BREWING_STAND,
         false,
         null
      );
      block(entries, "hopper", "Hopper", "Redstone", 11123664, () -> new ItemStack(Items.HOPPER), block -> block == Blocks.HOPPER, false, null);
      block(entries, "dropper", "Dropper", "Redstone", 11780302, () -> new ItemStack(Items.DROPPER), block -> block == Blocks.DROPPER, false, null);
      block(entries, "dispenser", "Dispenser", "Redstone", 9620715, () -> new ItemStack(Items.DISPENSER), block -> block == Blocks.DISPENSER, false, null);
      block(entries, "crafter", "Crafter", "Redstone", 9430726, () -> new ItemStack(Items.CRAFTER), block -> block == Blocks.CRAFTER, false, null);
      block(
         entries,
         "decorated_pot",
         "Decorated pot",
         "Decor",
         15705228,
         () -> new ItemStack(Items.DECORATED_POT),
         block -> block == Blocks.DECORATED_POT,
         false,
         null
      );
      block(
         entries,
         "chiseled_bookshelf",
         "Chiseled bookshelf",
         "Decor",
         14267534,
         () -> new ItemStack(Items.CHISELED_BOOKSHELF),
         block -> block == Blocks.CHISELED_BOOKSHELF,
         false,
         null
      );
      block(entries, "shelf", "Shelf", "Decor", 14795930, () -> new ItemStack(Items.OAK_SHELF), block -> block instanceof ShelfBlock, false, "Every wood");
      block(entries, "lectern", "Lectern", "Decor", 13607538, () -> new ItemStack(Items.LECTERN), block -> block == Blocks.LECTERN, false, null);
      block(entries, "jukebox", "Jukebox", "Decor", 16748498, () -> new ItemStack(Items.JUKEBOX), block -> block == Blocks.JUKEBOX, false, null);
      entity(
         entries,
         "chest_minecart",
         "Minecart with chest",
         16762223,
         () -> new ItemStack(Items.CHEST_MINECART),
         entity -> entity instanceof ChestMinecartEntity,
         true,
         null
      );
      entity(
         entries,
         "hopper_minecart",
         "Minecart with hopper",
         11518678,
         () -> new ItemStack(Items.HOPPER_MINECART),
         entity -> entity instanceof HopperMinecartEntity,
         false,
         null
      );
      entity(
         entries,
         "chest_boat",
         "Boat with chest",
         16038002,
         () -> new ItemStack(Items.OAK_CHEST_BOAT),
         entity -> entity instanceof AbstractChestBoatEntity,
         true,
         "Rafts too"
      );
      entity(
         entries,
         "pack_animal",
         "Pack animal",
         15255970,
         () -> new ItemStack(Items.SADDLE),
         entity -> entity instanceof AbstractDonkeyEntity abstractDonkeyEntity && abstractDonkeyEntity.hasChest(),
         false,
         "Donkeys, mules, llamas with a chest"
      );
      ALL = List.copyOf(entries);
   }

   public record Entry(
      String id,
      String name,
      String group,
      int color,
      Supplier<ItemStack> icon,
      @Nullable Predicate<Block> blocks,
      @Nullable Predicate<Entity> entities,
      boolean byDefault,
      @Nullable String note,
      int index
   ) {
   }
}
