package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.setting.MultiSelectSetting;
import dev.koth.visuals.render.SpriteContentsAccess;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EmptyBlockView;
import dev.koth.visuals.annotations.Nullable;

public final class BlockCatalog {
   public static final String ORES = "Ores";
   public static final String RARE = "Rare";
   public static final String BLOCKS = "Blocks";
   private static final Set<String> RARE_IDS = Set.of(
      "ancient_debris",
      "spawner",
      "trial_spawner",
      "vault",
      "budding_amethyst",
      "end_portal_frame",
      "dragon_egg",
      "beacon",
      "conduit",
      "sponge",
      "wet_sponge",
      "reinforced_deepslate",
      "suspicious_sand",
      "suspicious_gravel",
      "creaking_heart",
      "sculk_shrieker",
      "sculk_catalyst",
      "heavy_core",
      "end_portal",
      "nether_portal",
      "end_gateway",
      "bedrock",
      "obsidian",
      "crying_obsidian",
      "respawn_anchor",
      "enchanting_table",
      "ender_chest",
      "lodestone"
   );
   private static final Map<String, Integer> KNOWN = new HashMap<>();
   private static final Map<Block, Item> ITEMLESS;
   private static final Reference2IntOpenHashMap<Block> COLORS;

   private BlockCatalog() {
   }

   public static List<String> defaults() {
      return List.of("minecraft:diamond_ore", "minecraft:deepslate_diamond_ore", "minecraft:ancient_debris");
   }

   @Nullable
   static Block block(String id) {
      Identifier tryParse = Identifier.tryParse(id);
      return tryParse == null ? null : Registries.BLOCK.getOptionalValue(tryParse).orElse(null);
   }

   @Nullable
   static Block chosenAs(Block block) {
      if (ITEMLESS.containsKey(block)) {
         return block;
      } else {
         Item item = block.asItem();
         if (item == Items.AIR) {
            return null;
         } else {
            Block blockFromItem = Block.getBlockFromItem(item);
            return blockFromItem == Blocks.AIR ? block : blockFromItem;
         }
      }
   }

   static String group(Block block) {
      String text = Registries.BLOCK.getId(block).getPath();
      if (!text.endsWith("_ore") && !text.equals("ancient_debris")) {
         return RARE_IDS.contains(text) ? "Rare" : "Blocks";
      } else {
         return "Ores";
      }
   }

   static int color(Block block) {
      if (COLORS.containsKey(block)) {
         return COLORS.getInt(block);
      } else {
         String text = Registries.BLOCK.getId(block).getPath();
         Integer number = KNOWN.get(text);
         int color = number != null ? number : textureColor(block.getDefaultState());
         color = EspColors.readable(color) & 16777215;
         COLORS.put(block, color);
         return color;
      }
   }

   private static int textureColor(BlockState defaultState) {
      try {
         Sprite particleSprite = MinecraftClient.getInstance().getBlockRenderManager().getModel(defaultState).particleSprite();
         if (particleSprite.getContents() instanceof SpriteContentsAccess spriteContentsAccess && spriteContentsAccess.kothv$images() != null && spriteContentsAccess.kothv$images().length > 0) {
            NativeImage kothv$image = spriteContentsAccess.kothv$images()[0];
            int width = Math.min(particleSprite.getContents().getWidth(), kothv$image.getWidth());
            int height = Math.min(particleSprite.getContents().getHeight(), kothv$image.getHeight());
            double[] weighted = new double[4];
            double[] plain = new double[4];

            for (int i = 0; i < height; i++) {
               for (int j = 0; j < width; j++) {
                  int colorArgb = kothv$image.getColorArgb(j, i);
                  if (colorArgb >>> 24 >= 128) {
                     int red = colorArgb >> 16 & 0xFF;
                     int green = colorArgb >> 8 & 0xFF;
                     int blue = colorArgb & 0xFF;
                     int brightest = Math.max(red, Math.max(green, blue));
                     int darkest = Math.min(red, Math.min(green, blue));
                     double saturation = (brightest - darkest) / 255.0;
                     double weight = saturation * saturation * (0.3 + brightest / 255.0);
                     weighted[0] += red * weight;
                     weighted[1] += green * weight;
                     weighted[2] += blue * weight;
                     weighted[3] += weight;
                     plain[0] += red;
                     plain[1] += green;
                     plain[2] += blue;
                     plain[3]++;
                  }
               }
            }

            double[] chosen = weighted[3] > plain[3] * 0.012 ? weighted : plain;
            if (chosen[3] > 0.0) {
               return (int)Math.min(255.0, chosen[0] / chosen[3]) << 16
                  | (int)Math.min(255.0, chosen[1] / chosen[3]) << 8
                  | (int)Math.min(255.0, chosen[2] / chosen[3]);
            }
         }
      } catch (RuntimeException exception) {
      }

      return defaultState.getMapColor(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).color & 16777215;
   }

   public static List<MultiSelectSetting.Option> choices() {
      ArrayList<MultiSelectSetting.Option> arrayList = new ArrayList<>();

      for (Block block : Registries.BLOCK) {
         if (block != Blocks.AIR && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR) {
            Item orDefault = ITEMLESS.getOrDefault(block, block.asItem());
            if (orDefault != Items.AIR && chosenAs(block) == block) {
               String idText = Registries.BLOCK.getId(block).toString();
               arrayList.add(
                  new MultiSelectSetting.Option(
                     idText, block.getName().getString(), () -> new ItemStack(orDefault), group(block), color(block), Registries.BLOCK.getId(block).getPath(), true
                  )
               );
            }
         }
      }

      arrayList.sort(
         Comparator.<MultiSelectSetting.Option>comparingInt(option -> option.group().equals("Ores") ? 0 : (option.group().equals("Rare") ? 1 : 2))
            .thenComparing(MultiSelectSetting.Option::name)
      );
      return arrayList;
   }

   static {
      for (String text : new String[]{"", "deepslate_"}) {
         KNOWN.put(text + "diamond_ore", 6091494);
         KNOWN.put(text + "emerald_ore", 5435530);
         KNOWN.put(text + "gold_ore", 16766044);
         KNOWN.put(text + "iron_ore", 15909024);
         KNOWN.put(text + "copper_ore", 16094304);
         KNOWN.put(text + "coal_ore", 12104904);
         KNOWN.put(text + "lapis_ore", 7310591);
         KNOWN.put(text + "redstone_ore", 16735340);
      }

      KNOWN.put("nether_gold_ore", 16766044);
      KNOWN.put("nether_quartz_ore", 16051684);
      KNOWN.put("ancient_debris", 14718058);
      KNOWN.put("spawner", 16747100);
      KNOWN.put("trial_spawner", 16755051);
      KNOWN.put("vault", 9427199);
      KNOWN.put("budding_amethyst", 13081599);
      KNOWN.put("amethyst_cluster", 13081599);
      KNOWN.put("water", 6069503);
      KNOWN.put("lava", 16747068);
      KNOWN.put("fire", 16754252);
      KNOWN.put("soul_fire", 7334130);
      KNOWN.put("nether_portal", 11824127);
      KNOWN.put("end_portal", 7329480);
      KNOWN.put("end_portal_frame", 10477752);
      KNOWN.put("end_gateway", 7329480);
      KNOWN.put("obsidian", 10255359);
      KNOWN.put("crying_obsidian", 11824127);
      KNOWN.put("bedrock", 12104904);
      KNOWN.put("dragon_egg", 11824127);
      ITEMLESS = Map.of(
         Blocks.WATER,
         Items.WATER_BUCKET,
         Blocks.LAVA,
         Items.LAVA_BUCKET,
         Blocks.FIRE,
         Items.FLINT_AND_STEEL,
         Blocks.SOUL_FIRE,
         Items.SOUL_TORCH,
         Blocks.NETHER_PORTAL,
         Items.OBSIDIAN,
         Blocks.END_PORTAL,
         Items.ENDER_EYE,
         Blocks.END_GATEWAY,
         Items.ENDER_PEARL
      );
      COLORS = new Reference2IntOpenHashMap();
   }
}
