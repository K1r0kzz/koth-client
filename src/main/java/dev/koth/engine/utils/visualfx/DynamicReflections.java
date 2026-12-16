package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.DynamicReflectionsModule;
import dev.koth.engine.core.ModuleRegistry;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

public final class DynamicReflections {
   private static final Identifier ID = Identifier.of("kothvisuals", "dynamic_reflections");
   private static final Map<BlockPos, Integer> MATERIALS = new HashMap<>();
   private static final List<DynamicReflections.Surface> SURFACES = new ArrayList<>();
   private static final ByteBuffer DATA = ByteBuffer.allocateDirect(2736).order(ByteOrder.nativeOrder());
   private static final Matrix4f MATRIX = new Matrix4f();
   private static final Matrix4f INVERSE = new Matrix4f();
   private static Object world;
   private static BlockPos origin;
   private static int cursor;
   private static int nearCursor;
   private static int diameter;
   private static int ticks;
   private static boolean shaders;
   private static boolean failed;

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(DynamicReflections::tick);
   }

   private static boolean enabled() {
      return ModuleRegistry.getModule(DynamicReflectionsModule.class) != null && ModuleRegistry.getModule(DynamicReflectionsModule.class).isEnabled();
   }

   private static boolean selected(int m) {
      DynamicReflectionsModule s = (DynamicReflectionsModule)ModuleRegistry.getModule(DynamicReflectionsModule.class);

      return switch (m) {
         case 1 -> s.flag("water");
         case 2 -> s.flag("ice");
         case 3 -> s.flag("glass");
         case 4, 5 -> s.flag("metal");
         default -> false;
      };
   }

   private static void tick(MinecraftClient c) {
      if (world != c.world || !enabled()) {
         world = c.world;
         MATERIALS.clear();
         SURFACES.clear();
         origin = null;
         nearCursor = 0;
         cursor = 0;
         failed = false;
         shaders = FabricLoader.getInstance().isModLoaded("iris");
      }

      if (enabled() && c.world != null && c.player != null && !c.isPaused()) {
         ticks++;
         if (ticks % 20 == 1) {
            shaders = false;
            if (FabricLoader.getInstance().isModLoaded("iris")) {
               try {
                  Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                  shaders = (Boolean)api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
               } catch (LinkageError | ReflectiveOperationException var23) {
                  shaders = true;
               }
            }
         }

         if (!shaders) {
            DynamicReflectionsModule s = (DynamicReflectionsModule)ModuleRegistry.getModule(DynamicReflectionsModule.class);
            int q = ReflectionMath.quality(s.text("quality"));
            int radius = (int)Math.min(48.0, s.number("distance"));
            int d = radius * 2 + 1;
            if (origin == null || diameter != d || origin.getSquaredDistance(c.player.getBlockPos()) > 64.0 || cursor >= d * d * d) {
               origin = c.player.getBlockPos();
               diameter = d;
               cursor = 0;
            }

            MATERIALS.keySet()
               .removeIf(
                  px -> px.getSquaredDistance(c.player.getBlockPos()) > (radius + 2) * (radius + 2) || !c.world.isChunkLoaded(px.getX() >> 4, px.getZ() >> 4)
               );
            BlockPos center = c.player.getBlockPos();

            for (int i = 0; i < 1024 * (q + 1); i++) {
               BlockPos p;
               if (i < 256) {
                  int index = nearCursor;
                  nearCursor = (nearCursor + 1) % 729;
                  p = center.add(index % 9 - 4, index / 9 % 9 - 4, index / 81 - 4);
               } else {
                  if (cursor >= d * d * d) {
                     break;
                  }

                  int index = cursor++;
                  p = origin.add(index % d - radius, index / d % d - radius, index / (d * d) - radius);
               }

               if (!(p.getSquaredDistance(center) > (radius + 1) * (radius + 1)) && c.world.isChunkLoaded(p.getX() >> 4, p.getZ() >> 4)) {
                  int material = ReflectionMath.material(Registries.BLOCK.getId(c.world.getBlockState(p).getBlock()).toString());
                  if (material > 0 && selected(material) && visible(c, p, material)) {
                     if (MATERIALS.containsKey(p) || MATERIALS.size() < 8192) {
                        MATERIALS.put(p, material);
                     }
                  } else {
                     MATERIALS.remove(p);
                  }
               }
            }

            if (ticks % 4 == 0) {
               SURFACES.clear();
               ArrayList<BlockPos> positions = new ArrayList<>(MATERIALS.keySet());
               Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
               Vector3f look = new Vector3f(0.0F, 0.0F, -1.0F).rotate(c.gameRenderer.getCamera().getRotation());
               positions.sort(Comparator.comparingDouble(px -> {
                  Vec3d delta = Vec3d.ofCenter(px).subtract(camera);
                  return delta.lengthSquared() + (delta.x * look.x + delta.y * look.y + delta.z * look.z < 0.0 ? radius * radius : 0);
               }));
               int limit = new int[]{12, 24, 36, 48}[q];
               Set<BlockPos> used = new HashSet<>();

               for (BlockPos px : positions) {
                  if (SURFACES.size() >= limit) {
                     break;
                  }

                  if (!used.contains(px)) {
                     int m = ReflectionMath.material(Registries.BLOCK.getId(c.world.getBlockState(px).getBlock()).toString());
                     if (selected(m) && visible(c, px, m)) {
                        BlockState state = c.world.getBlockState(px);
                        double h = 1.0;
                        if (m == 1) {
                           if (!c.world.getFluidState(px.up()).isEmpty()) {
                              continue;
                           }

                           h = state.getFluidState().getHeight(c.world, px);
                        } else if (!state.isFullCube(c.world, px)) {
                           continue;
                        }

                        int left = px.getX();
                        int right = left;
                        int front = px.getZ();
                        int back = front;

                        while (px.getX() - left < 8 && matches(c, new BlockPos(left - 1, px.getY(), front), m, h, used)) {
                           left--;
                        }

                        while (right - left < 15 && matches(c, new BlockPos(right + 1, px.getY(), front), m, h, used)) {
                           right++;
                        }

                        while (px.getZ() - front < 8 && row(c, left, right, px.getY(), front - 1, m, h, used)) {
                           front--;
                        }

                        while (back - front < 15 && row(c, left, right, px.getY(), back + 1, m, h, used)) {
                           back++;
                        }

                        for (int x = left; x <= right; x++) {
                           for (int z = front; z <= back; z++) {
                              used.add(new BlockPos(x, px.getY(), z));
                           }
                        }

                        SURFACES.add(new DynamicReflections.Surface(new Box(left, px.getY(), front, right + 1, px.getY() + h, back + 1), m));
                     } else {
                        MATERIALS.remove(px);
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean visible(MinecraftClient c, BlockPos p, int material) {
      if (material == 0) {
         return false;
      } else {
         BlockState state = c.world.getBlockState(p);
         boolean exposed = false;
         if (material == 1) {
            exposed = c.world.getFluidState(p.up()).isEmpty() && c.world.getBlockState(p.up()).getCollisionShape(c.world, p.up()).isEmpty();
         } else {
            for (Direction direction : Direction.values()) {
               BlockPos next = p.offset(direction);
               if (c.world.isChunkLoaded(next.getX() >> 4, next.getZ() >> 4) && !c.world.getBlockState(next).isOpaqueFullCube()) {
                  exposed = true;
                  break;
               }
            }
         }

         return ReflectionMath.visibleSurface(material, exposed, state.isFullCube(c.world, p));
      }
   }

   private static boolean matches(MinecraftClient c, BlockPos p, int material, double height, Set<BlockPos> used) {
      if (!used.contains(p) && MATERIALS.containsKey(p) && c.world.isChunkLoaded(p.getX() >> 4, p.getZ() >> 4)) {
         BlockState state = c.world.getBlockState(p);
         return ReflectionMath.material(Registries.BLOCK.getId(state.getBlock()).toString()) == material && visible(c, p, material)
            ? material != 1 || Math.abs(state.getFluidState().getHeight(c.world, p) - height) < 0.001
            : false;
      } else {
         return false;
      }
   }

   private static boolean row(MinecraftClient c, int left, int right, int y, int z, int material, double height, Set<BlockPos> used) {
      for (int x = left; x <= right; x++) {
         if (!matches(c, new BlockPos(x, y, z), material, height, used)) {
            return false;
         }
      }

      return true;
   }

   private static void vec(double x, double y, double z, double w) {
      DATA.putFloat((float)x).putFloat((float)y).putFloat((float)z).putFloat((float)w);
   }

   private static void matrix(Matrix4f m) {
      float[] values = new float[16];
      m.get(values);

      for (float v : values) {
         DATA.putFloat(v);
      }
   }

   public static void render(ObjectAllocator pool) {
      MinecraftClient c = MinecraftClient.getInstance();
      if (enabled()
         && world == c.world
         && c.world != null
         && c.player != null
         && c.currentScreen == null
         && !ShaderPackSupport.active()
         && !failed
         && !SURFACES.isEmpty()
         && c.getFramebuffer().getDepthAttachment() != null
         && VisualProjection.copyWorldMatrix(MATRIX)) {
         DynamicReflectionsModule s = (DynamicReflectionsModule)ModuleRegistry.getModule(DynamicReflectionsModule.class);
         if (!(s.number("intensity") <= 0.0)) {
            Vec3d camera = c.gameRenderer.getCamera().getCameraPos();
            int q = ReflectionMath.quality(s.text("quality"));
            List<Entity> entities = c.world.getOtherEntities(null, c.player.getBoundingBox().expand(s.number("distance")), e -> !e.isSpectator());
            entities.sort(Comparator.comparingDouble(e -> e.squaredDistanceTo(camera)));
            int count = Math.min(32, entities.size());
            DATA.clear();
            matrix(MATRIX);
            matrix(INVERSE.set(MATRIX).invert());
            vec(SURFACES.size(), ReflectionMath.steps(q), s.number("intensity"), s.number("distance"));
            vec(
               s.number("roughness"),
               (ticks % 12000 + c.getRenderTickCounter().getTickProgress(false)) / 20.0,
               s.flag("entities") ? 1.0 : 0.0,
               s.flag("sky") ? 1.0 : 0.0
            );
            vec(s.flag("fresnel") ? 1.0 : 0.0, s.flag("smooth") ? 1.0 : 0.0, count, q);

            for (int i = 0; i < 48; i++) {
               if (i < SURFACES.size()) {
                  DynamicReflections.Surface a = SURFACES.get(i);
                  Box b = a.box;
                  vec(b.minX - camera.x, b.minY - camera.y, b.minZ - camera.z, a.material);
                  vec(b.maxX - camera.x, b.maxY - camera.y, b.maxZ - camera.z, 0.0);
               } else {
                  vec(0.0, 0.0, 0.0, 0.0);
                  vec(0.0, 0.0, 0.0, 0.0);
               }
            }

            for (int ix = 0; ix < 32; ix++) {
               if (ix < count) {
                  Box b = entities.get(ix).getBoundingBox().expand(0.08);
                  vec(b.minX - camera.x, b.minY - camera.y, b.minZ - camera.z, 0.0);
                  vec(b.maxX - camera.x, b.maxY - camera.y, b.maxZ - camera.z, 0.0);
               } else {
                  vec(0.0, 0.0, 0.0, 0.0);
                  vec(0.0, 0.0, 0.0, 0.0);
               }
            }

            DATA.flip();

            try {
               PostEffectProcessor effect = c.getShaderLoader().loadPostEffect(ID, DefaultFramebufferSet.MAIN_ONLY);
               if (effect == null) {
                  return;
               }

               PostEffectUniforms.upload(effect, "ReflectionConfig", DATA);
               effect.render(c.getFramebuffer(), pool);
            } catch (RuntimeException var10) {
               failed = true;
               LoggerFactory.getLogger("VisualFx").warn("Dynamic reflections disabled for incompatible rendering pipeline", var10);
            }
         }
      }
   }

   private DynamicReflections() {
   }

   private record Surface(Box box, int material) {
   }
}
