package dev.koth.donut.setting;

import java.util.function.Supplier;
import net.minecraft.block.Block;

/** One block of the Target Blocks list, with its highlight colour. */
public final class BlockFilterEntry {
  public final Value<Boolean> enabledSetting;
  public final Color colorSetting;
  private final Block block;

  public BlockFilterEntry(Block block, boolean enabled, int color) {
    this.block = block;
    this.enabledSetting = new Value<>(() -> enabled);
    this.colorSetting = new Color(color);
  }

  public Block getBlock() {
    return block;
  }

  public static final class Value<T> {
    private final Supplier<T> supplier;

    Value(Supplier<T> supplier) {
      this.supplier = supplier;
    }

    public T getValue() {
      return supplier.get();
    }
  }

  public static final class Color {
    private final int color;

    Color(int color) {
      this.color = color;
    }

    public int getInteger() {
      return color;
    }
  }
}
