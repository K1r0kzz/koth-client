package dev.koth.combatengine.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.mixin.accessor.GameRendererAccessor;
import dev.koth.combatengine.client.render.bridge.GlTextureBridge;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.util.Identifier;

public final class FramebufferBlur implements AutoCloseable {
   private static final Identifier EFFECT = Identifier.ofVanilla("blur");
   private static final String FRAMEBUFFER_NAME = "kothcombat_screen_frame";
   private Framebuffer framebuffer;
   private TextureView colorTexture;
   private TextureView depthTexture;
   private boolean active;
   private GpuTextureView importedColorAttachment;

   public void captureMainFramebuffer() {
      Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
      if (this.framebuffer == null) {
         this.framebuffer = new SimpleFramebuffer("kothcombat_screen_frame", main.textureWidth, main.textureHeight, true);
      } else if (this.framebuffer.textureWidth != main.textureWidth || this.framebuffer.textureHeight != main.textureHeight) {
         this.framebuffer.resize(main.textureWidth, main.textureHeight);
      }

      RenderSystem.getDevice()
         .createCommandEncoder()
         .copyTextureToTexture(main.getColorAttachment(), this.framebuffer.getColorAttachment(), 0, 0, 0, 0, 0, main.textureWidth, main.textureHeight);
      if (this.framebuffer.getColorAttachmentView() != this.importedColorAttachment) {
         this.importedColorAttachment = this.framebuffer.getColorAttachmentView();
         this.colorTexture = GlTextureBridge.importColor(KothCombatClient.renderDevice, this.importedColorAttachment);
         this.depthTexture = GlTextureBridge.importView(
            KothCombatClient.renderDevice, this.framebuffer.getDepthAttachmentView(), KothCombatClient.renderDevice.depthFormat()
         );
      }

      this.active = true;
   }

   public void applyBlur() {
      PostEffectProcessor effect = MinecraftClient.getInstance().getShaderLoader().loadPostEffect(EFFECT, DefaultFramebufferSet.MAIN_ONLY);
      if (effect != null) {
         effect.render(this.framebuffer, ((GameRendererAccessor)MinecraftClient.getInstance().gameRenderer).getPool());
      }
   }

   public void resetFrame() {
      this.active = false;
   }

   @Override
   public void close() {
      if (this.framebuffer != null) {
         this.framebuffer.delete();
      }
   }

   public Framebuffer framebuffer() {
      return this.framebuffer;
   }

   public TextureView colorTexture() {
      return this.colorTexture;
   }

   public TextureView depthTexture() {
      return this.depthTexture;
   }

   public boolean isActive() {
      return this.active;
   }
}
