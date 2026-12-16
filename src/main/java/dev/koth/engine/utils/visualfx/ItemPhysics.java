package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.ItemPhysicsPlus;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Box;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ItemPhysics {
   private static final WeakHashMap<ItemEntity, ItemPhysics.Motion> MOTION = new WeakHashMap<>();
   private static Object world;

   public static boolean enabled() {
      Module module = ModuleRegistry.getModule(ItemPhysicsPlus.class);
      return module != null && module.isEnabled();
   }

   public static void clear() {
      MOTION.clear();
      world = null;
   }

   public static void update(ItemEntity entity, ItemEntityRenderState state, float delta) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (world != client.world || !enabled()) {
         MOTION.clear();
         world = client.world;
      }

      ((ItemPhysics.State)state).visuals$setPose(null);
      if (enabled()) {
         ItemPhysicsPlus s = (ItemPhysicsPlus)ModuleRegistry.getModule(ItemPhysicsPlus.class);
         double time = (entity.age + delta) * 0.05;
         boolean ground = entity.isOnGround();
         boolean water = entity.isTouchingWater() && s.flag("water");
         ItemPhysics.Motion m = MOTION.get(entity);
         boolean fresh = m == null;
         if (fresh) {
            if (MOTION.size() >= 2048) {
               MOTION.clear();
            }

            m = new ItemPhysics.Motion();
            m.time = time;
            m.ground = ground;
            MOTION.put(entity, m);
         }

         double dt = Math.clamp(time - m.time, 0.0, 0.1);
         m.time = time;
         boolean varied = s.flag("random");
         int seed = entity.getId();
         double phase = varied ? ItemPhysicsMath.phase(seed) : 0.0;
         if (ground && !m.ground && !water) {
            m.landing = time;
         }

         m.ground = ground;
         Box bounds = state.itemRenderState.getModelBoundingBox();
         boolean flat = bounds.getLengthZ() <= 0.0626;
         float pitch = 0.0F;
         float yaw = (float)phase;
         float roll = 0.0F;
         if (water) {
            pitch = (flat ? (float) (Math.PI / 2) : 0.0F) + (float)Math.sin(time * 1.3 + phase) * 0.12F;
            yaw += (float)(time * 0.18);
            roll = (float)Math.cos(time * 0.9 + phase) * 0.08F;
         } else if (ground && s.flag("align")) {
            pitch = flat ? (float) (Math.PI / 2) : 0.0F;
            double age = time - m.landing;
            if (varied && s.flag("bounce") && age >= 0.0 && age < 1.0) {
               double rocking = Math.sin(age * (12.0 + ItemPhysicsMath.random(seed, 11) * 6.0))
                  * Math.exp(-age * 6.0)
                  * (1.0 - age)
                  * 0.14
                  * s.number("intensity");
               pitch += (float)(rocking * Math.cos(phase));
               roll = (float)(rocking * Math.sin(phase));
            }
         } else if (s.flag("rotation") && !ground) {
            double t = time * s.number("speed");
            double flutter = varied ? ItemPhysicsMath.flutter(seed, t) : 0.0;
            pitch = (float)(t * (varied ? ItemPhysicsMath.spin(seed, 0) : 2.3) + phase + flutter);
            yaw += (float)(t * (varied ? ItemPhysicsMath.spin(seed, 1) : 1.7));
            roll = (float)(t * (varied ? ItemPhysicsMath.spin(seed, 2) : 1.1) + phase * 0.7 - flutter * 0.65);
         } else if (ground && !s.flag("align")) {
            pitch = Float.NaN;
         }

         Quaternionf target = Float.isNaN(pitch) ? new Quaternionf(m.rotation) : new Quaternionf().rotationYXZ(yaw, pitch, roll);
         if (!fresh && s.flag("smooth")) {
            m.rotation.slerp(target, ItemPhysicsMath.blend(dt));
         } else {
            m.rotation.set(target);
         }

         double lift = ground && s.flag("bounce")
            ? ItemPhysicsMath.bounce(
               (time - m.landing) * (varied ? ItemPhysicsMath.bounceRate(seed) : 1.0),
               s.number("intensity") * (varied ? ItemPhysicsMath.bounceStrength(seed) : 1.0)
            )
            : 0.0;
         if (water) {
            lift = 0.035 + Math.sin(time * 1.8 + phase) * 0.025;
         }

         ((ItemPhysics.State)state)
            .visuals$setPose(
               new ItemPhysics.Pose(
                  new Quaternionf(m.rotation), (float)s.number("scale"), (float)lift, s.flag("stacks") ? Math.min(5, state.renderedAmount) : 1, phase
               )
            );
      }
   }

   public static void render(ItemEntityRenderState state, ItemPhysics.Pose pose, MatrixStack matrices, OrderedRenderCommandQueue queue) {
      Box box = state.itemRenderState.getModelBoundingBox();
      float min = Float.POSITIVE_INFINITY;
      Vector3f point = new Vector3f();

      for (int i = 0; i < 8; i++) {
         point.set((float)((i & 1) == 0 ? box.minX : box.maxX), (float)((i & 2) == 0 ? box.minY : box.maxY), (float)((i & 4) == 0 ? box.minZ : box.maxZ));
         pose.rotation.transform(point);
         min = Math.min(min, point.y);
      }

      for (int i = 0; i < pose.copies; i++) {
         matrices.push();
         double angle = pose.phase + i * 2.39996;
         double spread = i == 0 ? 0.0 : 0.045 * Math.sqrt(i) * pose.scale;
         matrices.translate(Math.cos(angle) * spread, 0.012 - min * pose.scale + pose.lift + i * 0.018 * pose.scale, Math.sin(angle) * spread);
         matrices.multiply(pose.rotation);
         matrices.scale(pose.scale, pose.scale, pose.scale);
         state.itemRenderState.render(matrices, queue, state.light, OverlayTexture.DEFAULT_UV, state.outlineColor);
         matrices.pop();
      }
   }

   private ItemPhysics() {
   }

   private static class Motion {
      Quaternionf rotation = new Quaternionf();
      double time;
      double landing = -10.0;
      double phase;
      boolean ground;
   }

   public record Pose(Quaternionf rotation, float scale, float lift, int copies, double phase) {
   }

   public interface State {
      ItemPhysics.Pose visuals$getPose();

      void visuals$setPose(ItemPhysics.Pose var1);
   }
}
