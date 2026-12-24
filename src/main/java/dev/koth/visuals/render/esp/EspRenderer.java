package dev.koth.visuals.render.esp;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.world.finder.SusChunkFinder;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.MultiSelectSetting;
import dev.koth.visuals.render.Renderer;
import dev.koth.visuals.gui.PickerHold;
import java.util.Locale;
import java.util.OptionalLong;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.Window;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.UnloadChunkS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4fc;
import dev.koth.visuals.annotations.Nullable;

public final class EspRenderer {
   public static final PlacementMarks PLACEMENTS = new PlacementMarks();
   static final EspFrame FRAME = new EspFrame();
   private static final VertexBatch BATCH = new VertexBatch();
   private static boolean framed;
   private static boolean shaders;
   private static boolean wasActive;
   private static long lastFrame;
   private static double clock;
   @Nullable
   private static String lastError;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private EspRenderer() {
   }

   public static void init() {
      StorageEspRenderer.init();
      BlockEspScanner.init();
   }

   public static void blockChanged(BlockPos pos, BlockState newState) {
      BlockEspScanner.blockChanged(pos, newState);
      BlockEntityPackets.blockChanged(pos, newState);
   }

   public static void chunkPacket(ChunkDataS2CPacket chunkDataS2CPacket) {
      BlockEntityPackets.chunk(chunkDataS2CPacket);
   }

   public static void blockEntityPacket(BlockEntityUpdateS2CPacket blockEntityUpdateS2CPacket) {
      BlockEntityPackets.update(blockEntityUpdateS2CPacket);
   }

   public static void blockEventPacket(BlockEventS2CPacket blockEventS2CPacket) {
      BlockEntityPackets.event(blockEventS2CPacket);
   }

   public static void forgetPacket(UnloadChunkS2CPacket unloadChunkS2CPacket) {
      BlockEntityPackets.forget(unloadChunkS2CPacket.pos());
   }

   private static boolean active() {
      return PLACEMENTS.active(System.nanoTime())
         || PlayerEspRenderer.active()
         || StorageEspRenderer.active()
         || BlockEspRenderer.active()
         || BlockEntityDebugRenderer.active()
         || TracerLines.active();
   }

   public static void beginFrame(Camera camera, Matrix4fc positionMatrix, Matrix4fc basicProjectionMatrix) {
      framed = active();
      if (!framed) {
         if (wasActive) {
            wasActive = false;
            EspPipeline.closeLayer();
         }
      } else {
         wasActive = true;
         EspFrame espFrame = FRAME;
         espFrame.viewProj.set(basicProjectionMatrix).mul(positionMatrix);
         espFrame.viewProj.invert(espFrame.inverse);
         espFrame.frustum.set(espFrame.viewProj);
         Vec3d cameraPos = camera.getCameraPos();
         espFrame.camX = cameraPos.x;
         espFrame.camY = cameraPos.y;
         espFrame.camZ = cameraPos.z;
         espFrame.right.set(camera.getDiagonalPlane()).negate();
         espFrame.up.set(camera.getVerticalPlane());
         espFrame.forward.set(camera.getHorizontalPlane());
         espFrame.partialTick = camera.getLastTickProgress();
         espFrame.projectionY = Math.abs(basicProjectionMatrix.m11());
         shaders = ClientBridge.irisCompatInUse();
         if (shaders) {
            HandMaskRenderer.want();
         }
      }
   }

   public static void render() {
      boolean renderFramed = framed;
      framed = false;
      long now = System.nanoTime();
      float deltaNow = lastFrame == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastFrame) / 1.0E9F);
      lastFrame = now;
      MinecraftClient client = MinecraftClient.getInstance();
      if (renderFramed && client.world != null && !client.options.hudHidden) {
         try {
            draw(client, deltaNow, now);
         } catch (Throwable error) {
            String errorText = error.toString();
            if (!errorText.equals(lastError)) {
               lastError = errorText;
               KothBase.LOGGER.error("KOTH ESP failed", error);
            }
         }
      }
   }

   private static void draw(MinecraftClient client, float dt, long now) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachmentView != null && depthAttachmentView != null) {
         EspFrame frame = FRAME;
         frame.dt = dt;
         frame.width = framebuffer.textureWidth;
         frame.height = framebuffer.textureHeight;
         frame.stub = framebuffer.textureHeight * 0.02F;
         frame.focal = frame.projectionY * framebuffer.textureHeight * 0.5F;
         clock += dt;
         frame.time = (float)(clock % 3600.0);
         crosshair(client, frame);
         VertexBatch batch = BATCH;
         batch.reset();
         PLACEMENTS.collect(batch, frame, now);
         BlockEspRenderer.collect(batch, frame, client);
         BlockEntityDebugRenderer.collect(batch, frame, client);
         StorageEspRenderer.collect(batch, frame, client);
         PlayerEspRenderer.collect(batch, frame, client);
         if (TracerLines.active()) {
            TracerLines.collect(batch, frame, SusChunkFinder.tracerColor());
         }

         if (batch.quads() > 0 && EspPipeline.ready()) {
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            GpuTextureView draw = shaders ? HandMaskRenderer.draw() : null;
            EspPipeline.draw(batch, frame, colorAttachmentView, depthAttachmentView, draw, timing ? beginTiming(commandEncoder) : null);
         }

         boolean anyCards = BlockEntityDebugRenderer.anyCards();
         if (PlayerLabels.any() || anyCards) {
            Renderer renderer = Renderer.get();
            renderer.beginWorld();
            PlayerLabels.players(renderer.worldCanvas(), frame);
            if (anyCards) {
               BlockEntityDebugRenderer.cards(renderer.worldCanvas());
            }

            renderer.flushWorld();
         }
      }
   }

   private static void crosshair(MinecraftClient client, EspFrame frame) {
      float originX;
      float frameHeight;
      if (ModuleManager.CUSTOM_CROSSHAIR.enabled()) {
         originX = frame.width * 0.5F;
         frameHeight = frame.height * 0.5F;
      } else {
         Window window = client.getWindow();
         double scaleFactor = window.getScaleFactor();
         originX = (float)(((window.getScaledWidth() - 15) / 2 + 7.5) * scaleFactor);
         frameHeight = (float)(((window.getScaledHeight() - 15) / 2 + 7.5) * scaleFactor);
      }

      frame.originX = originX;
      frame.originY = frame.height - frameHeight;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER
               .info("KOTH ESP: {} ms GPU per frame ({} quads)", String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), BATCH.quads());
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      GpuQuery timerQueryBegin = commandEncoder.timerQueryBegin();
      pendingQuery = timerQueryBegin;
      return timerQueryBegin;
   }

   public static void dev(String command) {
      String[] split = command.split(";");
      String verb = split[0];
      switch (verb) {
         case "type":
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.currentScreen != null && split.length > 1) {
               split[1].codePoints().forEach(codepoint -> client.currentScreen.charTyped(new CharInput(codepoint, 0)));
            }
            break;
         case "key":
            MinecraftClient devClient = MinecraftClient.getInstance();
            if (devClient.currentScreen != null && split.length > 1) {
               devClient.currentScreen.keyPressed(new KeyInput(Integer.parseInt(split[1]), 0, 0));
            }
            break;
         case "pickerhold":
            PickerHold.hold = split.length > 1 ? Float.parseFloat(split[1]) : -1.0F;
            break;
         case "choose":
            Module byId = ModuleManager.byId(split[1]);
            if (byId != null && byId.setting(split[2]) instanceof MultiSelectSetting multiSelectSetting) {
               multiSelectSetting.choose(split[3], split.length < 5 || Boolean.parseBoolean(split[4]));
            }
            break;
         case "timing":
            timing = split.length < 2 || Boolean.parseBoolean(split[1]);
            timingMillis = 0.0;
            timingFrames = 0;
            break;
         default:
            KothBase.LOGGER
               .info(
                  "ESP: {}; {}; {}; {} quads last frame; crosshair at {}, {}",
                  new Object[]{
                     StorageEspRenderer.describe(),
                     PlayerEspRenderer.describe(),
                     BlockEspRenderer.describe() + "; " + BlockEntityDebugRenderer.describe(),
                     BATCH.quads(),
                     FRAME.originX,
                     FRAME.originY
                  }
               );
      }
   }
}
