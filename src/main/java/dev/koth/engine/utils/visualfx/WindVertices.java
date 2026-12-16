package dev.koth.engine.utils.visualfx;

import net.minecraft.block.BlockState;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.SugarCaneBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;

public final class WindVertices implements VertexConsumer {
   private final VertexConsumer delegate;
   private final int type;
   private final double root;
   private final double height;
   private int weight;

   private WindVertices(VertexConsumer delegate, BlockState state, BlockPos p, int type) {
      this.delegate = delegate;
      this.type = type;
      boolean tall = state.contains(Properties.DOUBLE_BLOCK_HALF);
      this.height = tall ? 2.0 : 1.0;
      this.root = (p.getY() & 15) + state.getModelOffset(p).y - (tall && state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? 1 : 0);
   }

   public static VertexConsumer wrap(VertexConsumer target, BlockState state, BlockPos p) {
      if (WindFX.nativeTerrain() && state != null) {
         int type = state.isIn(BlockTags.LEAVES) ? 2 : (!(state.getBlock() instanceof PlantBlock) && !(state.getBlock() instanceof SugarCaneBlock) ? 0 : 1);
         return (VertexConsumer)(type == 0 ? target : new WindVertices(target, state, p, type));
      } else {
         return target;
      }
   }

   public VertexConsumer vertex(float x, float y, float z) {
      this.weight = this.type == 2 ? 127 : WindMath.weight(y - this.root, this.height);
      this.delegate.vertex(x, y, z);
      return this;
   }

   public VertexConsumer color(int red, int green, int blue, int alpha) {
      this.delegate.color(red, green, blue, alpha);
      return this;
   }

   public VertexConsumer color(int argb) {
      this.delegate.color(argb);
      return this;
   }

   public VertexConsumer texture(float u, float v) {
      this.delegate.texture(u, v);
      return this;
   }

   public VertexConsumer overlay(int u, int v) {
      this.delegate.overlay(u, v);
      return this;
   }

   public VertexConsumer light(int u, int v) {
      this.delegate.light(u & 0xFF | this.type << 8, v & 0xFF | this.weight << 8);
      return this;
   }

   public VertexConsumer normal(float x, float y, float z) {
      this.delegate.normal(x, y, z);
      return this;
   }

   public VertexConsumer lineWidth(float width) {
      this.delegate.lineWidth(width);
      return this;
   }
}
