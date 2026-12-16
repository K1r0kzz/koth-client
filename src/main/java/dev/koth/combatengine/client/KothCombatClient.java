package dev.koth.combatengine.client;

import dev.koth.combatengine.client.chunk.ChunkController;
import dev.koth.combatengine.client.chunk.ChunkScanManager;
import dev.koth.combatengine.client.config.ModuleConfig;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.FrameStartEvent;
import dev.koth.combatengine.client.friends.FriendManager;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.opengl.OpenGlDevice;
import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.dashboard.DashboardController;
import dev.koth.combatengine.client.handlers.HandlerManager;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.particle.ParticleManager;
import dev.koth.combatengine.client.render.RenderBackendManager;
import dev.koth.combatengine.client.render.bridge.GlFramebufferBridge;
import dev.koth.combatengine.client.render.bridge.RendererPlatformBridge;
import dev.koth.render.RenderCompat;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.render.world.WorldRenderContext;
import dev.koth.combatengine.client.runtime.ScriptEngine;
import dev.koth.combatengine.client.runtime.ScriptManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class KothCombatClient implements ModInitializer, SimpleSynchronousResourceReloadListener {
   public static final String ID = "kothcombat";
   public static KothCombatClient instance;
   public static ModuleManager ModuleManager;
   public static FriendManager friendManager;
   public static ScreenManager screenManager;
   public static ModuleConfig ModuleConfig;
   public static HandlerManager handlerManager;
   public static ChunkScanManager ChunkScanManager;
   public static volatile boolean eventsDisabled;
   public static long frameNumber;
   public static WorldRenderContext worldRenderer;
   public static ChunkController ChunkController;
   public static ParticleManager particleManager;
   public static RenderDevice renderDevice;
   public static CommandEncoder commandEncoder;
   public static UiRenderer uiRenderer;
   public static RenderBackendManager externalRenderer;
   public static boolean externalRendererActive;
   public static ScriptEngine scriptEngine;
   public static ScriptManager scriptManager;
   public static final Logger LOGGER = LoggerFactory.getLogger("kothcombat");

   public void onInitialize() {
      instance = this;
      ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(this);
      EventBus.register(this);
      EventBus.register(DashboardController.INSTANCE);
   }

   @Subscribe
   public void onFrameStart(FrameStartEvent event) {
      initializeReferencedClass(RenderDevice.class);
      if (renderDevice != null) {
         frameNumber++;
         renderDevice.beginFrame();
         commandEncoder = renderDevice.commandEncoder();
      }
   }

   private static boolean rendererUnavailable;

   /**
    * A drawing error of this engine. On macOS and phones it switches off the engine's own drawing and the game goes
    * on; elsewhere the error is passed on as before.
    */
   public static void rendererFailed(Throwable error) {
      if (!RenderCompat.limited()) {
         if (error instanceof Error fatal) {
            throw fatal;
         }

         throw (RuntimeException)error;
      }

      disableRenderer(error);
   }

   private static void disableRenderer(Throwable error) {
      LOGGER.error("Combat engine drawing is not available on this graphics driver; its HUD and ESP stay off, the game continues", error);
      rendererUnavailable = true;
      uiRenderer = null;
      worldRenderer = null;
      renderDevice = null;
      commandEncoder = null;
   }

   public static boolean ensureRenderResources() {
      if (rendererUnavailable) {
         return false;
      }

      try {
         return createRenderResources();
      } catch (RuntimeException | LinkageError error) {
         // This runs inside the resource reload: an exception here would leave the game on a black screen.
         disableRenderer(error);
         return false;
      }
   }

   private static boolean createRenderResources() {
      initializeReferencedClass(UiRenderer.class);
      initializeReferencedClass(RenderDevice.class);
      if (renderDevice == null) {
         renderDevice = createDefaultRenderDevice();
      }

      if (renderDevice == null) {
         return false;
      } else {
         if (uiRenderer == null) {
            uiRenderer = new UiRenderer(renderDevice);
            worldRenderer = new WorldRenderContext(renderDevice);
            DashboardController.INSTANCE.initialize(renderDevice);
            HudRenderer.INSTANCE.initialize(renderDevice);
            EventBus.register(HudRenderer.INSTANCE);
         }

         return uiRenderer != null;
      }
   }

   private static RenderDevice createDefaultRenderDevice() {
      RendererPlatformBridge platform = new RendererPlatformBridge();
      return new OpenGlDevice(new GlFramebufferBridge(), platform, OpenGlDevice.queryCapabilities(false));
   }

   public void reload(ResourceManager manager) {
      boolean firstInitialization = uiRenderer == null;
      ensureRenderResources();
      if (firstInitialization) {
         initializeReferencedClass(ParticleManager.class);
         if (particleManager != null) {
            initializeReferencedClass(ModuleManager.class);
            if (ModuleManager != null) {
               initializeReferencedClass(ModuleConfig.class);
               if (ModuleConfig != null && ModuleConfig.loading) {
                  particleManager.initialize();
                  ModuleConfig.load("_autosave");
                  ModuleConfig.loading = false;
               }
            }
         }
      }
   }

   public Identifier getFabricId() {
      return Identifier.of("kothcombat", "kothcombat");
   }

   public static void setExternalRendererEnabled(boolean enabled) {
      initializeReferencedClass(RenderBackendManager.class);
      if (enabled) {
         if (externalRenderer == null) {
            try {
               externalRenderer = new RenderBackendManager();
            } catch (Throwable var2) {
               LOGGER.error("Stream proof overlay unavailable; stream proof disabled", var2);
            }
         }
      } else if (externalRenderer != null) {
         externalRenderer.close();
         externalRenderer = null;
         initializeReferencedClass(UiRenderer.class);
         uiRenderer.clearFrameQueues();
      }

      externalRendererActive = enabled && externalRenderer != null;
   }

   private static void initializeReferencedClass(Class<?> type) {
      try {
         Class.forName(type.getName(), true, type.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }
   }
}
