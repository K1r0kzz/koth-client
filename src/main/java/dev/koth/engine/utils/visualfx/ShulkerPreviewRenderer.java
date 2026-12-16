package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.ShulkerPreview;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

public final class ShulkerPreviewRenderer {
   private Slot source;
   private ShulkerPreviewLayout layout;
   private boolean over;
   private long lastHover;
   private int anchorX;
   private int anchorY;

   private static boolean isShulker(ItemStack stack) {
      return !stack.isEmpty() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock;
   }

   private static ShulkerPreview module() {
      return (ShulkerPreview)ModuleRegistry.getModule(ShulkerPreview.class);
   }

   private static boolean permitted() {
      ShulkerPreview m = module();
      if (m != null && m.isEnabled()) {
         if (m.mode.getCurrentOption().equals("Hover")) {
            return true;
         } else {
            long w = MinecraftClient.getInstance().getWindow().getHandle();
            return GLFW.glfwGetKey(w, 340) == 1 || GLFW.glfwGetKey(w, 344) == 1;
         }
      } else {
         return false;
      }
   }

   private void clear() {
      this.source = null;
      this.layout = null;
      this.over = false;
   }

   public boolean blocksInput(double x, double y) {
      return this.source != null && this.layout != null && this.layout.contains(x, y) && permitted();
   }

   public boolean blocksInput() {
      return this.over && this.source != null && permitted();
   }

   public boolean render(DrawContext g, Slot focused, int mx, int my, int width, int height, boolean cursorEmpty) {
      if (permitted() && cursorEmpty) {
         long now = System.nanoTime();
         boolean inside = this.layout != null && this.layout.contains(mx, my);
         if (this.source != null && !isShulker(this.source.getStack())) {
            this.clear();
         }

         if (!inside && focused != null && isShulker(focused.getStack()) && focused != this.source) {
            this.source = focused;
            this.anchorX = mx;
            this.anchorY = my;
            this.lastHover = now;
         }

         if (this.source == null) {
            return false;
         } else {
            if (focused == this.source || inside) {
               this.lastHover = now;
            }

            if (now - this.lastHover > 400000000L) {
               this.clear();
               return false;
            } else {
               MinecraftClient c = MinecraftClient.getInstance();
               ShulkerPreview s = module();
               ItemStack stack = this.source.getStack();
               ContainerComponent data = (ContainerComponent)stack.get(DataComponentTypes.CONTAINER);
               DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
               if (data != null) {
                  data.copyTo(contents);
               }

               int top = s.name.isEnabled() ? 30 : 8;
               int panelHeight = top + 54 + 8 + (data == null ? 12 : 0);
               this.layout = ShulkerPreviewLayout.place(this.anchorX, this.anchorY, width, height, s.scale.getValue(), panelHeight);
               this.over = this.layout.contains(mx, my);
               int hovered = this.over ? this.layout.slot(mx, my, top) : -1;
               int tint = 10453685;
               if (s.tint.isEnabled() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock box && box.getColor() != null) {
                  tint = box.getColor().getEntityColor();
               }

               int alpha = (int)(255.0 * s.opacity.getValue());
               Matrix3x2fStack matrices = g.getMatrices();
               matrices.pushMatrix();
               matrices.translate((float)this.layout.x(), (float)this.layout.y());
               matrices.scale((float)this.layout.scale(), (float)this.layout.scale());
               g.fill(0, 0, 174, panelHeight, alpha << 24 | tint & 16777215);
               g.fill(1, 1, 173, panelHeight - 1, alpha << 24 | 1645603);
               if (s.name.isEnabled()) {
                  g.drawItem(stack, 7, 6);
                  String name = c.textRenderer.trimToWidth(stack.getName().getString(), 136);
                  g.drawText(c.textRenderer, name, 28, 6, -921353, false);
                  long occupied = contents.stream().filter(itemx -> !itemx.isEmpty()).count();
                  g.drawText(c.textRenderer, data == null ? "Contents unavailable" : occupied + " / 27 slots", 28, 18, -6775639, false);
                  g.fill(7, 26, 167, 27, 872415231);
               }

               for (int i = 0; i < 27; i++) {
                  ItemStack item = (ItemStack)contents.get(i);
                  int x = 6 + i % 9 * 18;
                  int y = top + i / 9 * 18;
                  if (s.empty.isEnabled() || !item.isEmpty()) {
                     g.fill(x, y, x + 17, y + 17, item.isEmpty() ? 285212671 : 486539263);
                  }

                  if (!item.isEmpty()) {
                     g.drawItem(item, x + 1, y + 1);
                     g.drawStackOverlay(c.textRenderer, item, x + 1, y + 1, s.counts.isEnabled() ? null : "");
                  }

                  if (i == hovered) {
                     g.fill(x, y, x + 17, y + 17, 1426063360 | tint & 16777215);
                  }
               }

               if (data == null) {
                  g.drawText(c.textRenderer, "No contents supplied by server", 7, top + 58, -5593935, false);
               }

               matrices.popMatrix();
               if (hovered >= 0 && s.tooltips.isEnabled() && !((ItemStack)contents.get(hovered)).isEmpty()) {
                  g.drawItemTooltip(c.textRenderer, (ItemStack)contents.get(hovered), mx, my);
               }

               return true;
            }
         }
      } else {
         this.clear();
         return false;
      }
   }
}
