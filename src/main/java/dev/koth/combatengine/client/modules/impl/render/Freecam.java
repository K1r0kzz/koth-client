package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.event.render.OcclusionGraphEvent;
import dev.koth.combatengine.client.event.render.WorldRenderEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.Setting;
import java.lang.invoke.MethodHandles;
import java.util.Objects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class Freecam extends Module {
   private Vec3d cameraPosition;
   private float cameraYaw;
   private float cameraPitch;
   private Perspective previousPerspective;
   private static FloatSetting speed;
   private static boolean perspectiveRefreshBypassed;
   private static final String SPEED_TOOLTIP;

   public Freecam() {
      super(new ModuleInfo(CatalogText.literal("Freecam"), CatalogText.literal("Free movement of camera"), ModuleCategory.RENDER));
   }

   public static void appendBootstrapSettings(Freecam Module) {
      CatalogSettings.append(Module, speed);
   }

   public static void assignBootstrapSettings(Freecam Module, FloatSetting preparedSpeed) {
      speed = preparedSpeed;
   }

   @Override
   public void postInitialize() {
      Perspective perspective = Perspective.FIRST_PERSON;
      initializeReferencedClass(Perspective.class);
      this.previousPerspective = perspective;
      initializeReferencedClass(FloatSetting.class);
      FloatSetting speedSetting = speed;
      initializeReferencedClass(Setting.class);
      speedSetting.tooltip(SPEED_TOOLTIP);
   }

   @Override
   public void onEnable() {
      boolean bypass = isPerspectiveRefreshBypassed();
      super.onEnable();
      if (!this.isOutsideWorld()) {
         initializeReferencedClass(MinecraftClient.class);
         MinecraftClient currentClient = client;
         if (!bypass) {
            if (Objects.requireNonNull(currentClient, "object reference is null").player == null) {
               this.setEnabled(false);
               return;
            }

            initializeReferencedClass(MinecraftClient.class);
            Vec3d position = Objects.requireNonNull(Objects.requireNonNull(client, "object reference is null").player, "object reference is null").getEyePos();
            initializeReferencedClass(Vec3d.class);
            this.cameraPosition = position;
            initializeReferencedClass(MinecraftClient.class);
            currentClient = client;
         }

         Perspective perspective = Objects.requireNonNull(Objects.requireNonNull(currentClient, "object reference is null").options, "object reference is null")
            .getPerspective();
         if (!bypass && perspective == null) {
            perspective = Perspective.FIRST_PERSON;
         }

         initializeReferencedClass(Perspective.class);
         this.previousPerspective = perspective;
         initializeReferencedClass(MinecraftClient.class);
         this.cameraYaw = Objects.requireNonNull(Objects.requireNonNull(client, "object reference is null").player, "object reference is null").getYaw();
         initializeReferencedClass(MinecraftClient.class);
         this.cameraPitch = Objects.requireNonNull(Objects.requireNonNull(client, "object reference is null").player, "object reference is null").getPitch();
      }
   }

   @Override
   public void onDisable() {
      boolean useStoredPerspective = isPerspectiveRefreshBypassed();
      super.onDisable();
      initializeReferencedClass(Vec3d.class);
      this.cameraPosition = null;
      initializeReferencedClass(MinecraftClient.class);
      MinecraftClient currentClient = client;
      if (!useStoredPerspective) {
         if (currentClient == null) {
            return;
         }

         initializeReferencedClass(MinecraftClient.class);
         currentClient = client;
      }

      if (Objects.requireNonNull(currentClient, "object reference is null").options != null) {
         initializeReferencedClass(Perspective.class);
         Perspective perspective = this.previousPerspective;
         if (!useStoredPerspective) {
            if (perspective == null) {
               return;
            }

            initializeReferencedClass(MinecraftClient.class);
            MinecraftClient perspectiveClient = client;
            perspective = Objects.requireNonNull(Objects.requireNonNull(perspectiveClient, "object reference is null").options, "object reference is null")
               .getPerspective();
         }

         initializeReferencedClass(Perspective.class);
         if (perspective != this.previousPerspective) {
            try {
               initializeReferencedClass(MinecraftClient.class);
               MinecraftClient restoreClient = client;
               GameOptions options = Objects.requireNonNull(restoreClient, "object reference is null").options;
               initializeReferencedClass(Perspective.class);
               Perspective restore = this.previousPerspective;
               Objects.requireNonNull(options, "object reference is null").setPerspective(restore);
            } catch (Exception var7) {
            }
         }
      }
   }

   public void rotateCamera(float yawDelta, float pitchDelta) {
      this.cameraYaw += yawDelta * 0.15F;
      this.cameraPitch = MathHelper.clamp(this.cameraPitch + pitchDelta * 0.15F, -90.0F, 90.0F);
   }

   @Subscribe
   private void onOcclusionGraph(OcclusionGraphEvent event) {
      initializeReferencedClass(Event.class);
      event.cancel();
   }

   @Subscribe
   private void onWorldRender(WorldRenderEvent event) {
      boolean bypass = isPerspectiveRefreshBypassed();
      if (bypass || !this.isOutsideWorld()) {
         initializeReferencedClass(Vec3d.class);
         if (this.cameraPosition != null) {
            initializeReferencedClass(FloatSetting.class);
            FloatSetting speedSetting = speed;
            initializeReferencedClass(FloatSetting.class);
            float speedValue = speedSetting.getValue();
            initializeReferencedClass(WorldRenderEvent.class);
            float distance = speedValue * event.getDynamicDeltaTicks();
            Vec3d forward = Vec3d.fromPolar(this.cameraPitch, this.cameraYaw);
            Vec3d right = forward.crossProduct(new Vec3d(0.0, 1.0, 0.0)).normalize();
            initializeReferencedClass(MinecraftClient.class);
            KeyBinding backward = client.options.forwardKey;
            if (!bypass) {
               if (backward.isPressed()) {
                  initializeReferencedClass(Vec3d.class);
                  Vec3d position = this.cameraPosition.add(forward.multiply(distance));
                  initializeReferencedClass(Vec3d.class);
                  this.cameraPosition = position;
               }

               initializeReferencedClass(MinecraftClient.class);
               backward = client.options.backKey;
            }

            if (backward.isPressed()) {
               initializeReferencedClass(Vec3d.class);
               Vec3d position = this.cameraPosition.subtract(forward.multiply(distance));
               initializeReferencedClass(Vec3d.class);
               this.cameraPosition = position;
            }

            initializeReferencedClass(MinecraftClient.class);
            MinecraftClient lateralClient = client;
            if (!bypass) {
               if (lateralClient.options.leftKey.isPressed()) {
                  initializeReferencedClass(Vec3d.class);
                  Vec3d position = this.cameraPosition.subtract(right.multiply(distance));
                  initializeReferencedClass(Vec3d.class);
                  this.cameraPosition = position;
               }

               initializeReferencedClass(MinecraftClient.class);
               lateralClient = client;
            }

            KeyBinding upward = lateralClient.options.rightKey;
            if (!bypass) {
               if (upward.isPressed()) {
                  initializeReferencedClass(Vec3d.class);
                  Vec3d position = this.cameraPosition.add(right.multiply(distance));
                  initializeReferencedClass(Vec3d.class);
                  this.cameraPosition = position;
               }

               initializeReferencedClass(MinecraftClient.class);
               upward = client.options.jumpKey;
            }

            if (upward.isPressed()) {
               initializeReferencedClass(Vec3d.class);
               Vec3d position = this.cameraPosition.add(0.0, distance, 0.0);
               initializeReferencedClass(Vec3d.class);
               this.cameraPosition = position;
            }

            initializeReferencedClass(MinecraftClient.class);
            if (client.options.sneakKey.isPressed()) {
               initializeReferencedClass(Vec3d.class);
               Vec3d position = this.cameraPosition.subtract(0.0, distance, 0.0);
               initializeReferencedClass(Vec3d.class);
               this.cameraPosition = position;
            }
         }
      }
   }

   @Subscribe
   private void onAttackAttempt(AttackAttemptEvent event) {
      initializeReferencedClass(Event.class);
      event.cancel();
   }

   @Subscribe
   private void onPacketReceive(PacketReceiveEvent event) {
      boolean checkPacketType = isPerspectiveRefreshEnabled();
      initializeReferencedClass(PacketReceiveEvent.class);
      Packet<?> packet = event.getPacket();
      if (!checkPacketType || packet instanceof DeathMessageS2CPacket) {
         DeathMessageS2CPacket death = (DeathMessageS2CPacket)packet;
         initializeReferencedClass(MinecraftClient.class);
         if (client.player != null) {
            int playerId = death.playerId();
            initializeReferencedClass(MinecraftClient.class);
            if (playerId == client.player.getId()) {
               this.setEnabled(false);
            }
         }
      }
   }

   @Subscribe
   private void onClientTick(ClientTickEvent event) {
      boolean bypass = isPerspectiveRefreshBypassed();
      initializeReferencedClass(MinecraftClient.class);
      MinecraftClient currentClient = client;
      if (!bypass) {
         if (currentClient.options.getPerspective() == Perspective.FIRST_PERSON) {
            return;
         }

         initializeReferencedClass(MinecraftClient.class);
         currentClient = client;
      }

      currentClient.options.setPerspective(Perspective.FIRST_PERSON);
   }

   public Vec3d getCameraPosition() {
      initializeReferencedClass(Vec3d.class);
      return this.cameraPosition;
   }

   public float getCameraYaw() {
      return this.cameraYaw;
   }

   public float getCameraPitch() {
      return this.cameraPitch;
   }

   public static void setPerspectiveRefreshBypassed(boolean bypassed) {
      perspectiveRefreshBypassed = bypassed;
   }

   public static boolean isPerspectiveRefreshBypassed() {
      return perspectiveRefreshBypassed;
   }

   public static boolean isPerspectiveRefreshEnabled() {
      return !isPerspectiveRefreshBypassed();
   }

   private static void initializeReferencedClass(Class<?> type) {
      try {
         Class.forName(type.getName(), true, type.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }
   }

   static {
      MethodHandles.lookup().lookupClass();
      if (isPerspectiveRefreshBypassed()) {
         setPerspectiveRefreshBypassed(true);
      }

      SPEED_TOOLTIP = "Timing";
   }
}
