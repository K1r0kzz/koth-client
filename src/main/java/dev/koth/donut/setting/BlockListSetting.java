package dev.koth.donut.setting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * Old-client block list. In KOTH it is a "blocks" row (the block picker), stored as block ids separated by
 * commas ("minecraft:diamond_ore,minecraft:ancient_debris"). Known blocks keep the old colours.
 */
public class BlockListSetting extends Setting<String> {
  public static final int count = -16711736;
  public static final String DEFAULT = "minecraft:diamond_ore,minecraft:deepslate_diamond_ore,minecraft:ancient_debris";
  private static final Map<Block, Integer> COLORS = new LinkedHashMap<>();
  private String cachedText;
  private List<BlockFilterEntry> cached = List.of();

  static {
    COLORS.put(Blocks.DIAMOND_ORE, -16711736);
    COLORS.put(Blocks.DEEPSLATE_DIAMOND_ORE, -16711736);
    COLORS.put(Blocks.EMERALD_ORE, -16711868);
    COLORS.put(Blocks.DEEPSLATE_EMERALD_ORE, -16711868);
    COLORS.put(Blocks.ANCIENT_DEBRIS, -39356);
    COLORS.put(Blocks.NETHER_GOLD_ORE, -10496);
    COLORS.put(Blocks.GOLD_ORE, -10496);
    COLORS.put(Blocks.DEEPSLATE_GOLD_ORE, -10496);
    COLORS.put(Blocks.IRON_ORE, -3618616);
    COLORS.put(Blocks.DEEPSLATE_IRON_ORE, -3618616);
    COLORS.put(Blocks.COAL_ORE, -12303292);
    COLORS.put(Blocks.DEEPSLATE_COAL_ORE, -12303292);
    COLORS.put(Blocks.COPPER_ORE, -4689101);
    COLORS.put(Blocks.DEEPSLATE_COPPER_ORE, -4689101);
    COLORS.put(Blocks.LAPIS_ORE, -12490271);
    COLORS.put(Blocks.DEEPSLATE_LAPIS_ORE, -12490271);
    COLORS.put(Blocks.REDSTONE_ORE, -65536);
    COLORS.put(Blocks.DEEPSLATE_REDSTONE_ORE, -65536);
    COLORS.put(Blocks.SPAWNER, -7846657);
    COLORS.put(Blocks.END_PORTAL_FRAME, -12255250);
    COLORS.put(Blocks.CHEST, -22016);
  }

  /** Box colour of a block: the old client's colour for the usual ones, otherwise the block's own map colour. */
  public static int colorOf(Block block) {
    Integer known = COLORS.get(block);
    if (known != null) return known;
    int map = block.getDefaultMapColor().color;
    return map == 0 ? count : 0xFF000000 | map;
  }

  public BlockListSetting(String name, String description) {
    super(name, description, DEFAULT);
  }

  /** Old default list; in KOTH the defaults live in the catalog row. */
  public void update3() {}

  @Override
  public String getValue() {
    var raw = raw();
    try {
      return raw == null ? defaultValue : raw.getAsString();
    } catch (RuntimeException error) {
      return defaultValue;
    }
  }

  public List<BlockFilterEntry> getList() {
    String text = getValue();
    if (text.equals(cachedText)) return cached;
    List<BlockFilterEntry> entries = new ArrayList<>();
    for (String part : text.split("[,;\\s]+")) {
      String id = part.trim().toLowerCase(Locale.ROOT);
      if (id.isEmpty()) continue;
      Identifier identifier = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
      if (identifier == null || !Registries.BLOCK.containsId(identifier)) continue;
      Block block = Registries.BLOCK.get(identifier);
      if (block == Blocks.AIR) continue;
      entries.add(new BlockFilterEntry(block, true, colorOf(block)));
    }
    cachedText = text;
    cached = List.copyOf(entries);
    return cached;
  }
}
