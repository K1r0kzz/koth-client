package dev.koth.visuals.module.impl.cosmetics.knives;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import org.joml.Quaternionfc;
import dev.koth.visuals.annotations.Nullable;

public final class KnifeItemContext {
   public final ItemDisplayContext context;
   public final MatrixStack poses;
   public final OrderedRenderCommandQueue collector;
   public final int light;
   public final int overlay;
   public final boolean foil;
   public final String camo;
   @Nullable
   public final Quaternionfc camera;
   public final float stageTime;
   @Nullable
   public final String stageTrick;

   public KnifeItemContext(
      ItemDisplayContext context,
      MatrixStack poses,
      OrderedRenderCommandQueue collector,
      int light,
      int overlay,
      boolean foil,
      String camo,
      @Nullable Quaternionfc quaternionfc,
      float stageTime,
      @Nullable String stageTrick
   ) {
      this.context = context;
      this.poses = poses;
      this.collector = collector;
      this.light = light;
      this.overlay = overlay;
      this.foil = foil;
      this.camo = camo;
      this.camera = quaternionfc;
      this.stageTime = stageTime;
      this.stageTrick = stageTrick;
   }

   public boolean stage() {
      return this.stageTime >= 0.0F;
   }
}
