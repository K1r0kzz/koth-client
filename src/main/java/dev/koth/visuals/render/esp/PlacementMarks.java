package dev.koth.visuals.render.esp;

import dev.koth.visuals.render.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import dev.koth.visuals.annotations.Nullable;

public final class PlacementMarks {
   private static final long LIFETIME = 1000000000L;
   private final List<PlacementMarks.Mark> marks = new ArrayList<>();
   private final EspStyle corners = new EspStyle();
   private final EspStyle outline = new EspStyle();
   @Nullable
   private BlockPos preview;
   private int previewColor;

   PlacementMarks() {
      this.corners.style = "Corners";
      this.corners.bracket = 0.18F;
      this.corners.fill = 0.0F;
      this.corners.reach = 4.0F;
      this.outline.radius = 0.85F;
      this.outline.reach = 5.0F;
      this.outline.glint = 0.22F;
      this.outline.fill = 0.16F;
      this.outline.rim = 8.0F;

      for (EspStyle espStyle : List.of(this.corners, this.outline)) {
         espStyle.hidden = espStyle.self = espStyle.fillHidden = espStyle.fillSelf = 0.0F;
      }
   }

   public void preview(@Nullable BlockPos pos, int previewColor) {
      this.preview = pos == null ? null : pos.toImmutable();
      this.previewColor = previewColor;
   }

   public void placed(BlockPos pos, int placementColor, long now) {
      this.marks.removeIf(mark -> mark.pos.equals(pos) || now - mark.start >= 1000000000L);
      this.marks.add(new PlacementMarks.Mark(pos.toImmutable(), placementColor, now));
      if (pos.equals(this.preview)) {
         this.preview = null;
      }
   }

   public void clear() {
      this.preview = null;
      this.marks.clear();
   }

   boolean active(long now) {
      while (!this.marks.isEmpty() && now - this.marks.getFirst().start >= 1000000000L) {
         this.marks.removeFirst();
      }

      return this.preview != null || !this.marks.isEmpty();
   }

   void collect(VertexBatch batch, EspFrame frame, long now) {
      if (this.preview != null) {
         box(batch, frame, this.corners, this.preview, ColorUtil.withAlpha(this.previewColor, 0.72F), 0.0F);
      }

      for (int i = 0; i < this.marks.size(); i++) {
         PlacementMarks.Mark mark = this.marks.get(i);
         float deltaNow = (float)(now - mark.start) / 1.0E9F;
         float smoothstep = 1.0F - EspGeometry.smoothstep(0.35F, 1.0F, deltaNow);
         if (!(smoothstep <= 0.0F)) {
            float flash = 0.45F * (1.0F - EspGeometry.smoothstep(0.0F, 0.18F, deltaNow));
            box(batch, frame, this.outline, mark.pos, ColorUtil.withAlpha(mark.color, smoothstep), flash);
         }
      }
   }

   private static void box(VertexBatch batch, EspFrame frame, EspStyle corners, BlockPos pos, int withAlpha, float flash) {
      int x = pos.getX();
      int y = pos.getY();
      int z = pos.getZ();
      EspGeometry.box(batch, frame, corners, x, y, z, x + 1, y + 1, z + 1, withAlpha, 1.0F, flash);
   }

   private record Mark(BlockPos pos, int color, long start) {
   }
}
