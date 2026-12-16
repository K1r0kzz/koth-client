package dev.koth.combatengine.client.rendering.impl.opengl.utils;

import java.util.HashMap;
import java.util.Map;

public final class GLShaderUniforms {
   private final Map<String, Integer> locations = new HashMap<>();
   private final Map<String, float[]> values = new HashMap<>();

   public int location(String name, int resolved) {
      return this.locations.computeIfAbsent(name, key -> resolved);
   }

   public void put(String name, float... value) {
      if (name != null && value != null) {
         this.values.put(name, (float[])value.clone());
      }
   }

   public float[] get(String name) {
      return this.values.get(name);
   }

   public boolean has(String name) {
      return this.values.containsKey(name);
   }

   public void clear() {
      this.locations.clear();
      this.values.clear();
   }

   public int size() {
      return this.values.size();
   }
}
