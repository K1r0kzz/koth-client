package dev.koth.combatengine.client.rendering.impl.opengl.api;

import java.util.ArrayList;
import java.util.List;

public final class GlAttributeBuilder {
   private final List<int[]> attributes = new ArrayList<>();
   private int stride;

   public GlAttributeBuilder attribute(int index, int components, int type) {
      int size = Math.max(1, components) * 4;
      this.attributes.add(new int[]{index, components, type, this.stride});
      this.stride += size;
      return this;
   }

   public GlAttributeBuilder padding(int bytes) {
      this.stride = this.stride + Math.max(0, bytes);
      return this;
   }

   public int stride() {
      return this.stride;
   }

   public int count() {
      return this.attributes.size();
   }

   public List<int[]> attributes() {
      return List.copyOf(this.attributes);
   }

   public int offsetOf(int index) {
      for (int[] attribute : this.attributes) {
         if (attribute[0] == index) {
            return attribute[3];
         }
      }

      return -1;
   }
}
