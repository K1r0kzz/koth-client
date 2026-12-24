package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.setting.MultiSelectSetting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import dev.koth.visuals.annotations.Nullable;

public final class BlockEntityCatalog {
   public static final String STORAGE = "Storage";
   public static final String WORK = "Workstations";
   public static final String LIFE = "Spawners";
   public static final String REDSTONE = "Redstone";
   public static final String DECOR = "Decor";
   private static final Map<String, String> GROUPS = new HashMap<>();
   private static final Map<String, Integer> COLORS = new HashMap<>();
   private static final Map<BlockEntityType<?>, Item> ICONS = new HashMap<>();

   private BlockEntityCatalog() {
   }

   public static List<String> defaults() {
      ArrayList<String> idTexts = new ArrayList<>();

      for (BlockEntityType blockEntityType : Registries.BLOCK_ENTITY_TYPE) {
         idTexts.add(Registries.BLOCK_ENTITY_TYPE.getId(blockEntityType).toString());
      }

      return idTexts;
   }

   static String id(BlockEntityType<?> type) {
      Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(type);
      return id == null ? "?" : id.toString();
   }

   static String name(BlockEntityType<?> type) {
      Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(type);
      if (id == null) {
         return "?";
      } else {
         String replace = id.getPath().replace('_', ' ');
         return replace.isEmpty() ? "?" : replace.substring(0, 1).toUpperCase(Locale.ROOT) + replace.substring(1);
      }
   }

   static String group(BlockEntityType<?> type) {
      Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(type);
      return id == null ? "Decor" : GROUPS.getOrDefault(id.getPath(), "Decor");
   }

   static int color(BlockEntityType<?> type) {
      Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(type);
      Integer color = id == null ? null : COLORS.get(id.getPath());
      if (color != null) {
         return color;
      } else {
         float rawId = Registries.BLOCK_ENTITY_TYPE.getRawId(type) * 0.618034F % 1.0F;
         return hsv(rawId, 0.42F, 1.0F);
      }
   }

   private static int hsv(float rawId, float strength, float brightness) {
      float hsvRawId = Math.abs(rawId * 6.0F - 3.0F) - 1.0F;
      float otherRawId = 2.0F - Math.abs(rawId * 6.0F - 2.0F);
      float nextRawId = 2.0F - Math.abs(rawId * 6.0F - 4.0F);
      hsvRawId = brightness * (1.0F - strength + strength * Math.max(0.0F, Math.min(1.0F, hsvRawId)));
      otherRawId = brightness * (1.0F - strength + strength * Math.max(0.0F, Math.min(1.0F, otherRawId)));
      nextRawId = brightness * (1.0F - strength + strength * Math.max(0.0F, Math.min(1.0F, nextRawId)));
      return Math.round(hsvRawId * 255.0F) << 16 | Math.round(otherRawId * 255.0F) << 8 | Math.round(nextRawId * 255.0F);
   }

   static Item icon(BlockEntityType<?> type) {
      Item icon = ICONS.get(type);
      if (icon != null) {
         return icon;
      } else {
         Item otherIcon = Items.BARRIER;

         for (Block block : Registries.BLOCK) {
            if (type.supports(block.getDefaultState()) && block.asItem() != Items.AIR) {
               otherIcon = block.asItem();
               break;
            }
         }

         ICONS.put(type, otherIcon);
         return otherIcon;
      }
   }

   @Nullable
   static BlockEntityType<?> type(String id) {
      Identifier tryParse = Identifier.tryParse(id);
      return tryParse == null ? null : Registries.BLOCK_ENTITY_TYPE.getOptionalValue(tryParse).orElse(null);
   }

   public static List<MultiSelectSetting.Option> choices() {
      ArrayList choices = new ArrayList();

      for (String text : new String[]{"Storage", "Workstations", "Spawners", "Redstone", "Decor"}) {
         ArrayList<MultiSelectSetting.Option> arrayList = new ArrayList<>();

         for (BlockEntityType type : Registries.BLOCK_ENTITY_TYPE) {
            if (group(type).equals(text)) {
               Item icon = icon(type);
               arrayList.add(new MultiSelectSetting.Option(id(type), name(type), () -> new ItemStack(icon), text, color(type), id(type), false));
            }
         }

         arrayList.sort(Comparator.comparing(MultiSelectSetting.Option::name));
         choices.addAll(arrayList);
      }

      return choices;
   }

   static {
      for (String text : new String[]{
         "chest",
         "trapped_chest",
         "ender_chest",
         "barrel",
         "shulker_box",
         "hopper",
         "dispenser",
         "dropper",
         "crafter",
         "decorated_pot",
         "chiseled_bookshelf",
         "shelf",
         "lectern",
         "jukebox"
      }) {
         GROUPS.put(text, "Storage");
      }

      for (String text : new String[]{"furnace", "blast_furnace", "smoker", "brewing_stand", "campfire", "enchanting_table", "beacon", "conduit", "bell"}) {
         GROUPS.put(text, "Workstations");
      }

      for (String text : new String[]{"mob_spawner", "trial_spawner", "vault", "creaking_heart", "beehive"}) {
         GROUPS.put(text, "Spawners");
      }

      for (String text : new String[]{
         "piston",
         "comparator",
         "daylight_detector",
         "sculk_sensor",
         "calibrated_sculk_sensor",
         "sculk_catalyst",
         "sculk_shrieker",
         "command_block",
         "structure_block",
         "jigsaw",
         "test_block",
         "test_instance_block"
      }) {
         GROUPS.put(text, "Redstone");
      }

      COLORS.put("chest", 16757852);
      COLORS.put("trapped_chest", 16740230);
      COLORS.put("ender_chest", 12160255);
      COLORS.put("barrel", 15319676);
      COLORS.put("shulker_box", 13213938);
      COLORS.put("furnace", 16749672);
      COLORS.put("blast_furnace", 16743786);
      COLORS.put("smoker", 14525567);
      COLORS.put("hopper", 11123664);
      COLORS.put("mob_spawner", 16747100);
      COLORS.put("trial_spawner", 16755051);
      COLORS.put("vault", 9427199);
      COLORS.put("beacon", 9433832);
      COLORS.put("sign", 15258278);
      COLORS.put("hanging_sign", 15258278);
      COLORS.put("command_block", 15902831);
      COLORS.put("structure_block", 12822760);
      COLORS.put("beehive", 16766044);
   }
}
