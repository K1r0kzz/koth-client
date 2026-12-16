package dev.koth.combatengine.client.render.texture;

import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import dev.koth.combatengine.client.render.bridge.MinecraftItemAtlasSurface;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.KeyedItemRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;

public class ItemTextureCache {
   private static final int ATLAS_SIZE = 2048;
   private final RenderDevice device;
   private final Map<Object, ItemTextureCache.Request> requests = new LinkedHashMap<>();
   private final Map<Object, ItemTextureCache.Entry> entries = new HashMap<>();
   private final Map<Object, Integer> slots = new HashMap<>();
   private final MinecraftItemAtlasSurface surface = new MinecraftItemAtlasSurface();
   private int tileSize;
   private TextureView atlasTexture;

   public ItemTextureCache(RenderDevice device) {
      this.device = device;
   }

   private static KeyedItemRenderState createRenderState(ItemStack stack, LivingEntity entity, int seed) {
      KeyedItemRenderState state = new KeyedItemRenderState();
      MinecraftClient client = MinecraftClient.getInstance();
      client.getItemModelManager().clearAndUpdate(state, stack, ItemDisplayContext.GUI, client.world, entity, seed);
      return state;
   }

   public ItemTextureCache.Entry request(ItemStack stack, LivingEntity entity, int seed) {
      if (stack != null && !stack.isEmpty() && MinecraftClient.getInstance().world != null && entity != null) {
         List<?> key = List.copyOf((List)createRenderState(stack, entity, seed).getModelKey());
         this.requests.putIfAbsent(key, new ItemTextureCache.Request(stack.copy(), entity, seed));
         return this.entries.get(key);
      } else {
         return null;
      }
   }

   public void clear() {
      this.releaseAtlas();
   }

   public void flush() {
      this.entries.clear();
      if (!this.requests.isEmpty()) {
         this.ensureAtlas();
         int columns = 2048 / this.tileSize;
         float uvSize = this.tileSize / 2048.0F;

         for (Map.Entry<Object, ItemTextureCache.Request> queued : this.requests.entrySet()) {
            ItemTextureCache.Request request = queued.getValue();
            KeyedItemRenderState state = createRenderState(request.stack(), request.entity(), request.seed());
            Integer slot = this.slots.get(queued.getKey());
            boolean newSlot = slot == null;
            if (newSlot) {
               if (this.slots.size() >= columns * columns) {
                  continue;
               }

               slot = this.slots.size();
               this.slots.put(queued.getKey(), slot);
            }

            if (newSlot || state.isAnimated()) {
               this.surface.renderTile(state, slot % columns * this.tileSize, slot / columns * this.tileSize, this.tileSize, !newSlot);
            }

            float left = slot % columns * uvSize;
            float top = 1.0F - slot / columns * uvSize;
            this.entries.put(queued.getKey(), new ItemTextureCache.Entry(this.atlasTexture, left, top, left + uvSize, top - uvSize));
         }

         this.requests.clear();
      }
   }

   private void ensureAtlas() {
      int requiredTileSize = 16 * MinecraftClient.getInstance().getWindow().getScaleFactor();
      if (this.atlasTexture == null || this.tileSize != requiredTileSize) {
         this.releaseAtlas();
         this.tileSize = requiredTileSize;
         this.surface.allocate();
         this.atlasTexture = GlTextureBridge.importColor(this.device, this.surface.colorView());
      }
   }

   private void releaseAtlas() {
      if (this.surface.hasColorTexture()) {
         this.surface.releaseTextures();
         this.atlasTexture = null;
         this.slots.clear();
         this.entries.clear();
      }
   }

   public record Entry(TextureView texture, float uLeft, float vTop, float uRight, float vBottom) {
   }

   private record Request(ItemStack stack, LivingEntity entity, int seed) {
   }
}
