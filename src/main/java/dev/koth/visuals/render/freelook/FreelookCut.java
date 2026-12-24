package dev.koth.visuals.render.freelook;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import dev.koth.visuals.module.impl.render.Freelook;
public final class FreelookCut {
   private static final String BODY = "u_KothBody";
   private static final String WINDOW = "u_KothWindow";
   private static final String NEAR = "u_KothNear";
   private static final String SPACE = "u_KothSpace";
   private static final String SPACE_AT = "u_KothSpaceAt";
   private static final String DRAW = "gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);";
   private static final String FRAGMENT_MAIN = "void main() {";
   private static final String FRAGMENT_END = "fragColor = _linearFog(color, v_FragDistance, u_FogColor, u_EnvironmentFog, u_RenderFog, fadeFactor);";
   private static final String SHADER = "blocks/block_layer_opaque";
   private static final double TIGHT = 0.6;
   private static final double WIDE_SHARE = 0.42;
   private static final double WIDE_LEAST = 1.2;
   private static final double WIDE_MOST = 5.0;
   private static final double GAP = 0.5;
   private static final double NEAR_SHARE = 0.3;
   private static final double NEAR_MOST = 3.5;
   private static final double APART_SHARE = 0.55;
   private static final double APART_MOST = 6.5;
   private static final double PASS = 0.25;
   private static final double PASS_SHARE = 0.42;
   private static final String TEST = "// KOTH Freelook: whether this pixel stands in front of you (see FreelookCut)\nuniform vec4 u_KothBody;     // your middle, from the camera; half the length of your body's middle line\nuniform vec4 u_KothWindow;   // the tight and the wide radius, how open round corners, how much nearer than you\nuniform vec4 u_KothNear;     // how close to the camera goes: in your place, elsewhere, in a plane it passes; how close is passing\nuniform sampler2D u_KothSpace; // FreelookSpace: around, closed\nuniform vec3 u_KothSpaceAt;  // the camera in FreelookSpace's blocks\nin vec3 kothgfxRel;\n\nbool kothgfxCovers() {\n    float away = length(kothgfxRel);\n    vec3 body = u_KothBody.xyz;\n    float you = length(body);\n    if (away > you + 2.0) {\n        return false;\n    }\n    // the way this face looks\n    vec3 side = cross(dFdx(kothgfxRel), dFdy(kothgfxRel));\n    float size = length(side);\n    side = size > 0.0 ? side / size : vec3(0.0);\n    float plane = dot(side, kothgfxRel);\n    if (away < you - 1.0 && (away < u_KothNear.x * u_KothWindow.z\n            || away < u_KothNear.z * (1.0 - smoothstep(0.0, u_KothNear.w, abs(plane))))) {\n        return true;\n    }\n    // where the line of sight passes closest to the upright line through your body\n    vec3 sight = kothgfxRel / away;\n    float along = dot(sight, body);\n    float up = clamp((along * sight.y - body.y) / max(1.0 - sight.y * sight.y, 1.0e-3), -u_KothBody.w, u_KothBody.w);\n    float at = along + up * sight.y;\n    float apart = at > 0.0 && away < at - u_KothWindow.w ? length(body + vec3(0.0, up, 0.0) - sight * at) : 1.0e6;\n    if (apart < u_KothWindow.x) {\n        return true;\n    }\n    bool near = away < min(u_KothNear.y, you - 1.0);\n    if (apart > u_KothWindow.y && !near) {\n        return false;\n    }\n    // the open block this face looks out into: which place is it in?\n    side *= plane > 0.0 ? -0.06 : 0.06;\n    ivec3 block = ivec3(mod(floor(kothgfxRel + side + u_KothSpaceAt), float(%1$d)));\n    vec2 place = texelFetch(u_KothSpace, ivec2(block.x + block.z * %1$d, block.y), 0).rg;\n    float open = max(place.g, place.r * u_KothWindow.z);\n    return apart < mix(u_KothWindow.x, u_KothWindow.y, open) || near && away < u_KothNear.y * open;\n}\n\n"
      .formatted(48);
   private static final Map<Object, Object> PROGRAMS = new HashMap<>();
   private static WeakReference<Object> renderer = new WeakReference<>(null);
   private static boolean building;
   private static boolean vertexDone;
   private static boolean fragmentDone;
   private static boolean failed;
   private static boolean ours;
   private static boolean bound;
   private static Vec3d eye = Vec3d.ZERO;
   private static double bodyX;
   private static double bodyY;
   private static double bodyZ;
   private static double bodyHalf;
   private static double wide;
   private static double near;
   private static double apart;
   private static double pass;
   private static boolean set;
   static boolean plain;
   private static boolean smartCull;
   private static boolean culledWithout;
   private static boolean entityCulling;

   private FreelookCut() {
   }

   public static boolean available() {
      return !failed && !PROGRAMS.isEmpty() && !ClientBridge.irisCompatInUse();
   }

   private static boolean on() {
      return set && ModuleManager.FREELOOK.passesWalls() && available();
   }

   @Nullable
   public static Object program(Object item, Object program) {
      ours = false;
      Freelook freelook = ModuleManager.FREELOOK;
      if (!failed && freelook.through() && (freelook.enabled() || freelook.active())) {
         if (renderer.get() != item) {
            PROGRAMS.values().forEach(FreelookCut::delete);
            PROGRAMS.clear();
            renderer = new WeakReference<>(item);
         }

         Object programItem = PROGRAMS.get(program);
         if (programItem == null) {
            programItem = build(item, program);
            if (programItem == null) {
               failed = true;
               return null;
            }

            PROGRAMS.put(program, programItem);
         }

         ours = on() && !plain;
         return ours ? programItem : null;
      } else {
         return null;
      }
   }

   @Nullable
   private static Object build(Object item, Object program) {
      building = true;
      fragmentDone = false;
      vertexDone = false;
      Object invoke = null;

      label118: {
         Object buildFreelook;
         try {
            Method declaredMethod = null;

            for (Class classValue = item.getClass(); classValue != null && declaredMethod == null; classValue = classValue.getSuperclass()) {
               for (Method method : classValue.getDeclaredMethods()) {
                  if (method.getName().equals("createShader") && method.getParameterCount() == 2 && method.getParameterTypes()[0] == String.class) {
                     declaredMethod = method;
                     break;
                  }
               }
            }

            if (declaredMethod == null) {
               throw new NoSuchMethodException("ShaderChunkRenderer.createShader");
            }

            declaredMethod.setAccessible(true);
            invoke = declaredMethod.invoke(item, "blocks/block_layer_opaque", program);
            if (!vertexDone || !fragmentDone) {
               KothBase.LOGGER.warn("Freelook: Sodium's chunk shader is not the one Through walls knows; it keeps to the first wall");
               break label118;
            }

            buildFreelook = invoke;
         } catch (LinkageError | RuntimeException | ReflectiveOperationException exception) {
            KothBase.LOGGER
               .warn(
                  "Freelook could not make its chunk shader; Through walls keeps to the first wall",
                  (exception instanceof InvocationTargetException invocationTargetException ? invocationTargetException.getCause() : exception)
               );
            break label118;
         } finally {
            building = false;
         }

         return buildFreelook;
      }

      delete(invoke);
      return null;
   }

   private static void delete(@Nullable Object deleteFreelook) {
      if (deleteFreelook != null) {
         try {
            deleteFreelook.getClass().getMethod("delete").invoke(deleteFreelook);
         } catch (RuntimeException | ReflectiveOperationException exception) {
            KothBase.LOGGER.debug("Freelook could not delete a chunk shader", exception);
         }
      }
   }

   @Nullable
   public static String patch(@Nullable String returnValue) {
      if (!building || returnValue == null) {
         return null;
      } else if (returnValue.contains("fragColor = _linearFog(color, v_FragDistance, u_FogColor, u_EnvironmentFog, u_RenderFog, fadeFactor);")
         && returnValue.contains("void main() {")) {
         fragmentDone = true;
         int freelook = returnValue.indexOf("void main() {");
         return returnValue.substring(0, freelook)
            + TEST
            + returnValue.substring(freelook)
               .replace(
                  "fragColor = _linearFog(color, v_FragDistance, u_FogColor, u_EnvironmentFog, u_RenderFog, fadeFactor);",
                  "if (kothgfxCovers()) {\n        discard;\n    }\n    fragColor = _linearFog(color, v_FragDistance, u_FogColor, u_EnvironmentFog, u_RenderFog, fadeFactor);"
               );
      } else {
         int vec3d = returnValue.indexOf("void main()");
         if (returnValue.contains("gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);") && vec3d >= 0) {
            vertexDone = true;
            return returnValue.substring(0, vec3d)
               + "out vec3 kothgfxRel;\n\n"
               + returnValue.substring(vec3d)
                  .replace(
                     "gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);",
                     "gl_Position = u_ProjectionMatrix * u_ModelViewMatrix * vec4(position, 1.0);\n    kothgfxRel = position;"
                  );
         } else {
            return null;
         }
      }
   }

   public static void begin() {
      if (ours) {
         int glGetInteger = GL11.glGetInteger(35725);
         int vec3d = glGetInteger == 0 ? -1 : GL20.glGetUniformLocation(glGetInteger, "u_KothBody");
         if (vec3d >= 0) {
            GL20.glUniform4f(vec3d, (float)bodyX, (float)bodyY, (float)bodyZ, (float)bodyHalf);
            GL20.glUniform4f(GL20.glGetUniformLocation(glGetInteger, "u_KothWindow"), 0.6F, (float)wide, ModuleManager.FREELOOK.behind(), 0.5F);
            GL20.glUniform4f(GL20.glGetUniformLocation(glGetInteger, "u_KothNear"), (float)near, (float)apart, (float)pass, 0.25F);
            int freelook = 48;
            GL20.glUniform3f(
               GL20.glGetUniformLocation(glGetInteger, "u_KothSpaceAt"),
               (float)(MathHelper.floorMod(eye.x, freelook) + freelook),
               (float)(MathHelper.floorMod(eye.y, freelook) + freelook),
               (float)(MathHelper.floorMod(eye.z, freelook) + freelook)
            );
            GL20.glUniform1i(GL20.glGetUniformLocation(glGetInteger, "u_KothSpace"), 7);
            FreelookSpace.bind();
            bound = true;
         }
      }
   }

   public static void end() {
      if (bound) {
         bound = false;
         FreelookSpace.unbind();
      }
   }

   public static void frame(Entity entity, Vec3d position, Vec3d pos, double distance, double frameSeconds) {
      MinecraftClient frameClient = MinecraftClient.getInstance();
      if (frameClient.world != null) {
         double deltaClientY = position.y - entity.getStandingEyeHeight();
         double height = entity.getHeight();
         double maxDeltaClientY = deltaClientY + 0.6;
         double frameDeltaClientY = deltaClientY + height - 0.35;
         if (maxDeltaClientY > frameDeltaClientY) {
            maxDeltaClientY = frameDeltaClientY = deltaClientY + height * 0.5;
         }

         eye = pos;
         bodyX = position.x - pos.x;
         bodyY = (maxDeltaClientY + frameDeltaClientY) * 0.5 - pos.y;
         bodyZ = position.z - pos.z;
         bodyHalf = (frameDeltaClientY - maxDeltaClientY) * 0.5;
         wide = MathHelper.clamp(distance * 0.42, 1.2, 5.0);
         near = Math.min(distance * 0.3, 3.5);
         apart = Math.min(distance * 0.55, 6.5);
         pass = distance * 0.42;
         FreelookSpace.update(frameClient.world, position.x, deltaClientY, position.z, height, frameSeconds);
         set = true;
      }
   }

   public static void off() {
      if (set) {
         set = false;
         FreelookSpace.forget();
      }
   }

   public static boolean hides(Box boundingBox) {
      return on()
         && covers(
            (boundingBox.minX + boundingBox.maxX) * 0.5 - eye.x,
            (boundingBox.minY + boundingBox.maxY) * 0.5 - eye.y,
            (boundingBox.minZ + boundingBox.maxZ) * 0.5 - eye.z,
            boundingBox.getAverageSideLength() * 0.5
         );
   }

   public static boolean hides(BlockPos pos) {
      return on() && covers(pos.getX() + 0.5 - eye.x, pos.getY() + 0.5 - eye.y, pos.getZ() + 0.5 - eye.z, 0.5);
   }

   public static boolean hides(double dx, double freelook, double dz, double radius) {
      return on() && covers(dx, freelook, dz, radius);
   }

   private static boolean covers(double deltaX, double deltaY, double deltaZ, double averageSideLength) {
      double length = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
      if (length < Math.max(0.001, near * ModuleManager.FREELOOK.behind())) {
         return true;
      } else {
         double coversLength = deltaX / length;
         double freelook = deltaY / length;
         double progress = deltaZ / length;
         double otherLength = coversLength * bodyX + freelook * bodyY + progress * bodyZ;
         double coversBodyHalf = MathHelper.clamp((otherLength * freelook - bodyY) / Math.max(1.0 - freelook * freelook, 0.001), -bodyHalf, bodyHalf);
         double deltaMinX = otherLength + coversBodyHalf * freelook;
         if (!(deltaMinX <= 0.0) && !(length > deltaMinX - 0.5 - averageSideLength)) {
            double deltaBodyX = bodyX - coversLength * deltaMinX;
            double deltaBodyY = bodyY + coversBodyHalf - freelook * deltaMinX;
            double deltaBodyZ = bodyZ - progress * deltaMinX;
            double nextLength = Math.sqrt(deltaBodyX * deltaBodyX + deltaBodyY * deltaBodyY + deltaBodyZ * deltaBodyZ);
            if (nextLength > wide && length > apart) {
               return false;
            } else {
               int x = MathHelper.floor(deltaX + eye.x);
               int y = MathHelper.floor(deltaY + eye.y);
               int z = MathHelper.floor(deltaZ + eye.z);
               double around = Math.max(FreelookSpace.closed(x, y, z), FreelookSpace.around(x, y, z) * ModuleManager.FREELOOK.behind());
               return around > 0.02 && (nextLength < MathHelper.lerp(around, 0.6, wide) || length < apart * around);
            }
         } else {
            return false;
         }
      }
   }

   public static void cullBefore() {
      culledWithout = false;
      if (ModuleManager.FREELOOK.seesThrough()) {
         MinecraftClient client = MinecraftClient.getInstance();
         smartCull = client.chunkCullingEnabled;
         client.chunkCullingEnabled = false;
         culledWithout = true;
      }
   }

   public static void cullAfter() {
      if (culledWithout) {
         MinecraftClient.getInstance().chunkCullingEnabled = smartCull;
         culledWithout = false;
      }
   }

   public static void hookEntityCulling() {
      if (!entityCulling) {
         if (!FabricLoader.getInstance().isModLoaded("entityculling")) {
            entityCulling = true;
         } else {
            try {
               Class forName = Class.forName("dev.tr7zw.entityculling.EntityCullingModBase");
               Object otherItem = forName.getField("instance").get(null);
               if (otherItem == null) {
                  return;
               }

               Function function = item -> ModuleManager.FREELOOK.passesWalls();
               forName.getMethod("addDynamicEntityWhitelist", Function.class).invoke(otherItem, function);
               forName.getMethod("addDynamicBlockEntityWhitelist", Function.class).invoke(otherItem, function);
               KothBase.LOGGER.info("Freelook: EntityCulling lets everything through while Through walls is out");
            } catch (LinkageError | RuntimeException | ReflectiveOperationException exception) {
               KothBase.LOGGER.warn("Freelook could not reach EntityCulling; you may disappear behind walls", exception);
            }

            entityCulling = true;
         }
      }
   }
}
