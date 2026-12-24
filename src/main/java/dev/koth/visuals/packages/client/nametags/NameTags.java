package dev.koth.visuals.packages.client.nametags;

import dev.koth.visuals.hud.animation.AnimationTiming;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.mixin.EntityRendererInvokerMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.render.NameTagsModule;
import dev.koth.visuals.render.nametags.TagCardRenderer;
import dev.koth.visuals.render.nametags.TagTextLayout;
import dev.koth.visuals.client.nickhider.NickHiderManager;
import dev.koth.visuals.packages.client.roles.RolesPrefix;
import dev.koth.visuals.packages.client.theme.Theme;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.Renderer;
import dev.koth.visuals.gui.ThemePalette;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAttachmentType;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;

public final class NameTags {
   private static final RenderStateDataKey<Entity> ENTITY = RenderStateDataKey.create(() -> "kothgfx:name_tag");
   private static final float LIFT = 0.3F;
   private static final float ITEM_LIFT = 0.55F;
   private static final float GRACE = 0.12F;
   private static final float OFFSCREEN_HOLD = 4.0F;
   private static final float WALL_DIM = 0.4F;
   private static final float SNEAK_DIM = 0.62F;
   private static final float OCCLUSION_INTERVAL = 0.05F;
   private static final int RAYS_PER_FRAME = 48;
   private static final double RAY_BLOCKS = 64.0;
   private static final double LOOK_COS = 0.9925;
   private static final int MAX_ITEMS = 256;
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Vector4f clip = new Vector4f();
   private static float focal = 1.428148F;
   private static double camX;
   private static double camY;
   private static double camZ;
   private static float forwardX;
   private static float forwardY;
   private static float forwardZ = -1.0F;
   private static boolean framed;
   private static final List<NameTags.TagSubmission> submitted = new ArrayList<>();
   private static final Int2ObjectOpenHashMap<NameTags.TrackedEntity> entities = new Int2ObjectOpenHashMap();
   private static final List<NameTags.ItemPile> piles = new ArrayList<>();
   private static final List<NameTags.DrawEntry> drawables = new ArrayList<>();
   private static final List<NameTags.ItemSample> items = new ArrayList<>();
   private static final List<NameTags.ItemSample> itemPool = new ArrayList<>();
   @Nullable
   private static ClientWorld lastLevel;
   private static long lastNanos;
   private static float clock;
   private static int raysLeft;
   private static boolean timing;
   private static double timingMillis;
   private static double timingUpdate;
   private static double timingDraw;
   private static double timingWorst;
   private static int timingFrames;
   private static int timingTags;

   private NameTags() {
   }

   private static NameTagsModule module() {
      return ModuleManager.NAME_TAGS;
   }

   public static void beginFrame(Camera camera, Matrix4fc modelView, Matrix4fc projection) {
      submitted.clear();
      framed = module().enabled();
      if (framed) {
         viewProj.set(projection).mul(modelView);
         focal = Math.abs(projection.m11());
         Vec3d cameraPos = camera.getCameraPos();
         camX = cameraPos.x;
         camY = cameraPos.y;
         camZ = cameraPos.z;
         Vector3fc horizontalPlane = camera.getHorizontalPlane();
         forwardX = horizontalPlane.x();
         forwardY = horizontalPlane.y();
         forwardZ = horizontalPlane.z();
      }
   }

   public static void extract(Entity entity, EntityRenderState entityRenderState) {
      boolean eligible = framed && entityRenderState.displayName != null && handles(entity);
      if (eligible || ((FabricRenderState) entityRenderState).getData(ENTITY) != null) {
         ((FabricRenderState) entityRenderState).setData(ENTITY, eligible ? entity : null);
      }
   }

   private static boolean handles(Entity entity) {
      NameTagsModule nameTagsModule = module();
      if (entity instanceof PlayerLikeEntity) {
         return true;
      } else {
         return entity instanceof ItemEntity ? !nameTagsModule.items.is("Off") : nameTagsModule.mobs.enabled() && entity instanceof LivingEntity && !(entity instanceof ArmorStandEntity);
      }
   }

   public static boolean capture(EntityRenderState entityRenderState, MatrixStack matrices) {
      Entity entity = ((FabricRenderState) entityRenderState).getData(ENTITY);
      if (entity == null || !framed) {
         return false;
      } else if (entity instanceof ItemEntity) {
         return true;
      } else {
         Vec3d nameLabelPos = entityRenderState.nameLabelPos;
         Text displayName = entityRenderState.displayName;
         if (nameLabelPos != null && displayName != null) {
            PlayerEntityRenderState playerState = entityRenderState instanceof PlayerEntityRenderState player ? player : null;
            float earLift = playerState != null && playerState.extraEars ? 0.25F : 0.0F;
            Vector3f transformPosition = matrices.peek().getPositionMatrix().transformPosition((float)nameLabelPos.x, (float)nameLabelPos.y + earLift, (float)nameLabelPos.z, new Vector3f());
            submitted.add(
               new NameTags.TagSubmission(
                  entity,
                  camX + transformPosition.x,
                  camY + transformPosition.y,
                  camZ + transformPosition.z,
                  displayName,
                  playerState != null ? playerState.playerName : null,
                  !entityRenderState.sneaking,
                  playerState != null ? playerState.skinTextures.body().texturePath() : null
               )
            );
            return true;
         } else {
            return true;
         }
      }
   }

   public static boolean showOwn(LivingEntity living) {
      NameTagsModule nameTagsModule = module();
      if (nameTagsModule.enabled() && nameTagsModule.own.enabled()) {
         MinecraftClient client = MinecraftClient.getInstance();
         return living == client.player
            && living == client.getCameraEntity()
            && !client.options.getPerspective().isFirstPerson()
            && MinecraftClient.isHudEnabled()
            && !living.isInvisible()
            && !false;
      } else {
         return false;
      }
   }

   public static boolean bounds(Entity entity, float[] outBounds) {
      NameTags.TrackedEntity trackedEntity = entities.get(entity.getId());
      if (trackedEntity != null && trackedEntity.entity == entity && Renderer.get().frame() - trackedEntity.drawnFrame <= 1L) {
         outBounds[0] = trackedEntity.left;
         outBounds[1] = trackedEntity.top;
         outBounds[2] = trackedEntity.right;
         outBounds[3] = trackedEntity.bottom;
         return true;
      } else {
         return false;
      }
   }

   public static void clear() {
      entities.clear();
      piles.clear();
      submitted.clear();
      drawables.clear();
   }

   public static void render() {
      boolean wasFramed = framed;
      framed = false;
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld world = client.world;
      if (wasFramed && world != null) {
         if (world != lastLevel) {
            clear();
            lastLevel = world;
         }

         long frameStart = System.nanoTime();
         float deltaSeconds = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(frameStart - lastNanos) / 1.0E9F);
         lastNanos = frameStart;
         clock += deltaSeconds;
         raysLeft = 48;
         NameTagsModule nameTagsModule = module();
         float tickDelta = client.getRenderTickCounter().getTickProgress(true);
         Canvas worldCanvas = Renderer.get().worldCanvas();
         updateEntities(world, nameTagsModule, deltaSeconds, tickDelta);
         updatePiles(world, nameTagsModule, deltaSeconds, tickDelta);
         submitted.clear();
         long updateEnd = System.nanoTime();
         if (!client.options.hudHidden) {
            Renderer renderer = Renderer.get();
            renderer.beginWorld();
            float width = worldCanvas.width();
            float height = worldCanvas.height();
            drawables.clear();
            ObjectIterator iterator = entities.values().iterator();

            while (iterator.hasNext()) {
               NameTags.TrackedEntity trackedEntity = (NameTags.TrackedEntity)iterator.next();
               trackedEntity.place(width, height, nameTagsModule);
            }

            for (NameTags.ItemPile pile : piles) {
               pile.place(width, height, nameTagsModule);
            }

            if (!drawables.isEmpty()) {
               drawables.sort(Comparator.<NameTags.DrawEntry>comparingDouble(entry -> entry.distance).reversed());
               TagCardRenderer.Style style = nameTagsModule.look();
               float opacity = nameTagsModule.opacity.floatValue();

               for (NameTags.DrawEntry drawable : drawables) {
                  drawable.draw(worldCanvas, style, opacity);
               }
            }

            long drawEnd = System.nanoTime();
            renderer.flushWorld();
            if (timing) {
               time(frameStart, updateEnd, drawEnd);
            }
         }
      } else {
         if (!entities.isEmpty() || !piles.isEmpty()) {
            clear();
         }
      }
   }

   private static void updateEntities(ClientWorld world, NameTagsModule nameTagsModule, float deltaSeconds, float tickDelta) {
      for (NameTags.TagSubmission submission : submitted) {
         if (withinEntityRange(submission.entity, nameTagsModule)) {
            NameTags.TrackedEntity tracked = entities.get(submission.entity.getId());
            if (tracked == null || tracked.entity != submission.entity) {
               tracked = new NameTags.TrackedEntity(submission.entity);
               entities.put(submission.entity.getId(), tracked);
            }

            tracked.submit(submission, nameTagsModule, tickDelta);
         }
      }

      submitFar(world, nameTagsModule, tickDelta);
      ObjectIterator fastIterator = entities.int2ObjectEntrySet().fastIterator();

      while (fastIterator.hasNext()) {
         NameTags.TrackedEntity trackedEntity = (NameTags.TrackedEntity)((Entry)fastIterator.next()).getValue();
         if (!trackedEntity.update(world, nameTagsModule, deltaSeconds, tickDelta)) {
            fastIterator.remove();
         }
      }
   }

   private static void submitFar(ClientWorld world, NameTagsModule nameTagsModule, float tickDelta) {
      MinecraftClient client = MinecraftClient.getInstance();
      Entity cameraEntity = client.getCameraEntity();
      EntityRenderManager entityRenderDispatcher = client.getEntityRenderDispatcher();
      double range = nameTagsModule.entityRange.get();
      double rangeSq = range * range;

      for (Entity submitFarEntity : world.getEntities()) {
         if (submitFarEntity != cameraEntity && !(submitFarEntity instanceof ItemEntity) && handles(submitFarEntity)) {
            double distanceSq = submitFarEntity.squaredDistanceTo(camX, camY, camZ);
            NameTags.TrackedEntity entity = entities.get(submitFarEntity.getId());
            boolean tracked = entity != null && entity.entity == submitFarEntity;
            if (!(distanceSq > rangeSq) && (!tracked || !entity.seen)) {
               EntityRendererInvokerMixin renderer = (EntityRendererInvokerMixin)entityRenderDispatcher.getRenderer(submitFarEntity);
               if (renderer.kothv$shouldShowName(submitFarEntity, distanceSq)) {
                  Text nameTag = renderer.kothv$nameTag(submitFarEntity);
                  Vec3d pointNullable = submitFarEntity.getAttachments().getPointNullable(EntityAttachmentType.NAME_TAG, 0, submitFarEntity.getLerpedYaw(tickDelta));
                  if (nameTag != null && pointNullable != null) {
                     ClientPlayerLikeEntity playerLike = submitFarEntity instanceof ClientPlayerLikeEntity player ? player : null;
                     Text mannequinName = playerLike != null && distanceSq < 100.0 ? playerLike.getMannequinName() : null;
                     float earLift = playerLike != null && playerLike.hasExtraEars() ? 0.25F : 0.0F;
                     if (!tracked) {
                        entity = new NameTags.TrackedEntity(submitFarEntity);
                        entities.put(submitFarEntity.getId(), entity);
                     }

                     entity.submit(
                        new NameTags.TagSubmission(
                           submitFarEntity,
                           MathHelper.lerp(tickDelta, submitFarEntity.lastRenderX, submitFarEntity.getX()) + pointNullable.x,
                           MathHelper.lerp(tickDelta, submitFarEntity.lastRenderY, submitFarEntity.getY()) + pointNullable.y + earLift,
                           MathHelper.lerp(tickDelta, submitFarEntity.lastRenderZ, submitFarEntity.getZ()) + pointNullable.z,
                           RolesPrefix.name(submitFarEntity, nameTag),
                           mannequinName,
                           !submitFarEntity.isSneaky(),
                           playerLike != null ? playerLike.getSkin().body().texturePath() : null
                        ),
                        nameTagsModule,
                        tickDelta
                     );
                  }
               }
            }
         }
      }
   }

   private static boolean withinEntityRange(Entity entity, NameTagsModule nameTagsModule) {
      double range = nameTagsModule.entityRange.get();
      return entity.squaredDistanceTo(camX, camY, camZ) <= range * range;
   }

   private static int textKey(NameTagsModule nameTagsModule) {
      return NickHiderManager.generation() * 31 * 31 + (nameTagsModule.teamColours.enabled() ? 1 : 0) * 31 + (nameTagsModule.font.is("Minecraft") ? 1 : 0);
   }

   private static float walls(NameTagsModule nameTagsModule) {
      String wall = nameTagsModule.walls.get();

      return switch (wall) {
         case "Hide" -> 0.0F;
         case "Show" -> 1.0F;
         default -> 0.4F;
      };
   }

   private static void updatePiles(ClientWorld world, NameTagsModule nameTagsModule, float deltaSeconds, float tickDelta) {
      for (NameTags.ItemPile pile : piles) {
         pile.seen = false;
      }

      if (!nameTagsModule.items.is("Off")) {
         gather(world, nameTagsModule, tickDelta);
      }

      Iterator iterator = piles.iterator();

      while (iterator.hasNext()) {
         NameTags.ItemPile currentPile = (NameTags.ItemPile)iterator.next();
         if (!currentPile.update(world, nameTagsModule, deltaSeconds)) {
            iterator.remove();
         }
      }
   }

   private static void gather(ClientWorld world, NameTagsModule nameTagsModule, float tickDelta) {
      double range = nameTagsModule.itemRange.get();
      double rangeSq = range * range;
      itemPool.addAll(items);
      items.clear();

      for (Entity entity : world.getEntities()) {
         if (entity instanceof ItemEntity itemEntity && !itemEntity.isRemoved() && !itemEntity.getStack().isEmpty()) {
            double x = MathHelper.lerp(tickDelta, itemEntity.lastX, itemEntity.getX());
            double y = MathHelper.lerp(tickDelta, itemEntity.lastY, itemEntity.getY());
            double z = MathHelper.lerp(tickDelta, itemEntity.lastZ, itemEntity.getZ());
            double dx = x - camX;
            double dy = y - camY;
            double dz = z - camZ;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (!(distanceSq > rangeSq)) {
               NameTags.ItemSample sample = itemPool.isEmpty() ? new NameTags.ItemSample() : itemPool.removeLast();
               sample.stack = itemEntity.getStack();
               sample.x = x;
               sample.y = y;
               sample.z = z;
               sample.distance2 = distanceSq;
               items.add(sample);
               if (items.size() == 256) {
                  break;
               }
            }
         }
      }

      if (!items.isEmpty()) {
         items.sort(Comparator.comparingDouble(sample -> sample.distance2));
         int count = items.size();
         double[] xs = new double[count];
         double[] ys = new double[count];
         double[] zs = new double[count];
         int[] clusterOf = new int[count];

         for (int sampleIndex = 0; sampleIndex < count; sampleIndex++) {
            NameTags.ItemSample itemSample = items.get(sampleIndex);
            xs[sampleIndex] = itemSample.x;
            ys[sampleIndex] = itemSample.y;
            zs[sampleIndex] = itemSample.z;
         }

         int clusterCount;
         if (nameTagsModule.piles.enabled()) {
            clusterCount = TagStyle.cluster(xs, ys, zs, count, 1.25, clusterOf);
         } else {
            int index = 0;

            while (index < count) {
               clusterOf[index] = index++;
            }

            clusterCount = count;
         }

         int aimedCluster = -1;
         if (nameTagsModule.items.is("Looking at")) {
            aimedCluster = aimed(clusterCount, clusterOf, count);
            if (aimedCluster < 0) {
               return;
            }
         }

         for (int clusterIndex = 0; clusterIndex < clusterCount; clusterIndex++) {
            if (aimedCluster < 0 || clusterIndex == aimedCluster) {
               double sumX = 0.0;
               double sumZ = 0.0;
               double maxY = -Double.MAX_VALUE;
               int members = 0;

               for (int itemIndex = 0; itemIndex < count; itemIndex++) {
                  if (clusterOf[itemIndex] == clusterIndex) {
                     sumX += xs[itemIndex];
                     sumZ += zs[itemIndex];
                     maxY = Math.max(maxY, ys[itemIndex]);
                     members++;
                  }
               }

               sumX /= members;
               sumZ /= members;
               NameTags.ItemPile pile = match(sumX, maxY, sumZ);
               pile.x = sumX;
               pile.y = maxY + 0.55F;
               pile.z = sumZ;
               pile.top = maxY;
               pile.seen = true;
               pile.fill(clusterIndex, clusterOf, count, nameTagsModule);
            }
         }
      }
   }

   private static int aimed(int clusterCount, int[] clusterOf, int count) {
      int best = -1;
      double bestDot = 0.9925;

      for (int i = 0; i < clusterCount; i++) {
         for (int j = 0; j < count; j++) {
            if (clusterOf[j] == i) {
               NameTags.ItemSample itemSample = items.get(j);
               double dx = itemSample.x - camX;
               double dy = itemSample.y + 0.2 - camY;
               double dz = itemSample.z - camZ;
               double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
               double dot = (dx * forwardX + dy * forwardY + dz * forwardZ) / Math.max(1.0E-6, length);
               if (dot > bestDot) {
                  bestDot = dot;
                  best = i;
               }
            }
         }
      }

      return best;
   }

   private static NameTags.ItemPile match(double x, double y, double z) {
      NameTags.ItemPile best = null;
      double bestDistanceSq = 2.25;

      for (NameTags.ItemPile pile : piles) {
         if (!pile.seen) {
            double dx = pile.x - x;
            double dy = pile.top - y;
            double dz = pile.z - z;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq < bestDistanceSq) {
               bestDistanceSq = distanceSq;
               best = pile;
            }
         }
      }

      if (best == null) {
         best = new NameTags.ItemPile();
         piles.add(best);
      }

      return best;
   }

   static String icon(Entity entity) {
      EntityType type = entity.getType();
      if (type == EntityType.WOLF) {
         return "dog";
      } else if (type == EntityType.CAT || type == EntityType.OCELOT) {
         return "cat";
      } else if (type == EntityType.PARROT || type == EntityType.CHICKEN || type == EntityType.BAT) {
         return "bird";
      } else if (type == EntityType.RABBIT) {
         return "rabbit";
      } else if (type == EntityType.TURTLE) {
         return "turtle";
      } else if (type == EntityType.BEE
         || type == EntityType.SPIDER
         || type == EntityType.CAVE_SPIDER
         || type == EntityType.SILVERFISH
         || type == EntityType.ENDERMITE) {
         return "bug";
      } else if (entity instanceof Monster) {
         return "skull";
      } else if (entity instanceof MerchantEntity) {
         return "user-round";
      } else {
         SpawnGroup spawnGroup = type.getSpawnGroup();
         return spawnGroup != SpawnGroup.WATER_CREATURE
               && spawnGroup != SpawnGroup.WATER_AMBIENT
               && spawnGroup != SpawnGroup.UNDERGROUND_WATER_CREATURE
               && spawnGroup != SpawnGroup.AXOLOTLS
            ? "paw-print"
            : "fish";
      }
   }

   static int rarity(ItemStack stack) {
      return switch (stack.getRarity()) {
         case UNCOMMON -> -8054;
         case RARE -> -8394766;
         case EPIC -> -1595649;
         default -> Theme.tint(-4607274);
      };
   }

   private static boolean project(double x, double y, double z) {
      clip.set((float)(x - camX), (float)(y - camY), (float)(z - camZ), 1.0F);
      viewProj.transform(clip);
      return clip.w > 0.05F;
   }

   private static float sx(float width) {
      return (clip.x / clip.w * 0.5F + 0.5F) * width;
   }

   private static float sy(float height) {
      return (0.5F - clip.y / clip.w * 0.5F) * height;
   }

   private static float distance(double x, double y, double z) {
      double dx = x - camX;
      double dy = y - camY;
      double dz = z - camZ;
      return (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static boolean takeRays(double x, double y, double z) {
      int cost = 2 * Math.max(1, (int)Math.ceil(distance(x, y, z) / 64.0));
      if (raysLeft < cost) {
         if (raysLeft < 48) {
            return false;
         }

         cost = raysLeft;
      }

      raysLeft -= cost;
      return true;
   }

   private static boolean visible(ClientWorld world, double x, double y, double z) {
      Vec3d from = new Vec3d(camX, camY, camZ);
      Vec3d to = new Vec3d(x, y, z);
      return from.squaredDistanceTo(to) < 1.0E-4
         ? true
         : world.raycast(new RaycastContext(from, to, ShapeType.VISUAL, FluidHandling.NONE, ShapeContext.absent())).getType() == Type.MISS;
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingMillis = 0.0;
      timingUpdate = 0.0;
      timingDraw = 0.0;
      timingWorst = 0.0;
      timingFrames = 0;
      timingTags = 0;
   }

   private static void time(long frameStart, long updateEnd, long drawEnd) {
      long now = System.nanoTime();
      timingMillis += (now - frameStart) / 1000000.0;
      timingUpdate += (updateEnd - frameStart) / 1000000.0;
      timingDraw += (drawEnd - updateEnd) / 1000000.0;
      timingWorst = Math.max(timingWorst, (updateEnd - frameStart) / 1000000.0);
      timingTags = timingTags + drawables.size();
      if (++timingFrames == 240) {
         Renderer.FrameStats stats = Renderer.get().worldStats();
         KothBase.LOGGER
            .info(
               "Name tags: {} ms CPU per frame (update {}, slowest {}, draw {}, flush {}), {} tags, {} quads in {} passes, {} captures",
               new Object[]{
                  String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames),
                  String.format(Locale.ROOT, "%.3f", timingUpdate / timingFrames),
                  String.format(Locale.ROOT, "%.3f", timingWorst),
                  String.format(Locale.ROOT, "%.3f", timingDraw / timingFrames),
                  String.format(Locale.ROOT, "%.3f", (timingMillis - timingUpdate - timingDraw) / timingFrames),
                  timingTags / timingFrames,
                  stats.quads,
                  stats.passes,
                  stats.captures
               }
            );
         timingMillis = 0.0;
         timingUpdate = 0.0;
         timingDraw = 0.0;
         timingWorst = 0.0;
         timingFrames = 0;
         timingTags = 0;
      }
   }

   private record TagSubmission(Entity entity, double x, double y, double z, Text name, @Nullable Text score, boolean seeThrough, @Nullable Identifier skin) {
   }

   private static final class TrackedEntity {
      final Entity entity;
      final TagCardRenderer.EntityCard tag = new TagCardRenderer.EntityCard();
      final Spring presence = new Spring(0.0F, 240.0F, 29.0F);
      final Spring wall = Spring.smooth(1.0F);
      final Spring bar = new Spring(1.0F, 200.0F, 28.0F);
      @Nullable
      Text name;
      @Nullable
      Text score;
      @Nullable
      Identifier skin;
      int textKey;
      boolean seeThrough = true;
      boolean seen;
      float lastSeen;
      double x;
      double y;
      double z;
      double offsetX;
      double offsetY;
      double offsetZ;
      float nextTest;
      boolean occluded;
      float lastHealth = -1.0F;
      float ghost;
      float ghostHold;
      boolean onScreen;
      float left;
      float top;
      float right;
      float bottom;
      long drawnFrame = -4611686018427387904L;

      TrackedEntity(Entity entity) {
         this.entity = entity;
      }

      void submit(NameTags.TagSubmission submission, NameTagsModule nameTagsModule, float tickDelta) {
         this.seen = true;
         this.lastSeen = NameTags.clock;
         this.x = submission.x;
         this.y = submission.y;
         this.z = submission.z;
         this.offsetX = submission.x - MathHelper.lerp(tickDelta, this.entity.lastX, this.entity.getX());
         this.offsetY = submission.y - MathHelper.lerp(tickDelta, this.entity.lastY, this.entity.getY());
         this.offsetZ = submission.z - MathHelper.lerp(tickDelta, this.entity.lastZ, this.entity.getZ());
         this.seeThrough = submission.seeThrough;
         Text score = nameTagsModule.belowName.enabled() ? submission.score : null;
         Identifier id = nameTagsModule.faces.enabled() ? submission.skin : null;
         int key = NameTags.textKey(nameTagsModule);
         TagTextLayout layout = this.tag.name;
         if (layout == null || layout.dynamic || key != this.textKey || !Objects.equals(submission.name, this.name) || !Objects.equals(score, this.score) || layout.stale()
            )
          {
            boolean vanillaFont = nameTagsModule.font.is("Minecraft");
            this.tag.name = TagTextLayout.of(submission.name, 9.0F, FontManager.SEMIBOLD, FontManager.BOLD, ThemePalette.TEXT, nameTagsModule.teamColours.enabled(), vanillaFont);
            this.tag.score = score == null
               ? null
               : TagTextLayout.of(score, 7.0F, FontManager.MEDIUM, FontManager.SEMIBOLD, ThemePalette.TEXT_2, nameTagsModule.teamColours.enabled(), vanillaFont);
            this.name = submission.name;
            this.score = score;
            this.textKey = key;
         }

         this.skin = id;
         this.tag.skin = id;
         this.tag.icon = id == null && nameTagsModule.faces.enabled() && !(this.entity instanceof PlayerLikeEntity) ? NameTags.icon(this.entity) : null;
      }

      boolean update(ClientWorld world, NameTagsModule nameTagsModule, float deltaSeconds, float tickDelta) {
         boolean valid = !this.entity.isRemoved() && this.entity.getEntityWorld() == world;
         boolean dead = this.entity instanceof LivingEntity living && living.isDead();
         if (!this.seen && valid) {
            this.x = MathHelper.lerp(tickDelta, this.entity.lastX, this.entity.getX()) + this.offsetX;
            this.y = MathHelper.lerp(tickDelta, this.entity.lastY, this.entity.getY()) + this.offsetY;
            this.z = MathHelper.lerp(tickDelta, this.entity.lastZ, this.entity.getZ()) + this.offsetZ;
         }

         float presenceTarget;
         if (!dead && !this.firstPerson() && NameTags.withinEntityRange(this.entity, nameTagsModule)) {
            if (this.seen || NameTags.clock - this.lastSeen < 0.12F) {
               presenceTarget = 1.0F;
            } else if (valid && !this.onScreen && NameTags.clock - this.lastSeen < 4.0F) {
               presenceTarget = this.presence.target();
            } else {
               presenceTarget = 0.0F;
            }
         } else {
            presenceTarget = 0.0F;
         }

         float presenceValue = this.presence.target(presenceTarget).update(AnimationTiming.HOVER.dt(deltaSeconds));
         if (presenceValue <= 0.002F && presenceTarget == 0.0F) {
            return false;
         } else {
            float wallAlpha = NameTags.walls(nameTagsModule);
            boolean tested = false;
            if (this.seeThrough && wallAlpha >= 1.0F) {
               this.occluded = false;
            } else if (presenceTarget > 0.0F && (this.onScreen || this.nextTest == 0.0F) && NameTags.clock >= this.nextTest && NameTags.takeRays(this.x, this.y, this.z)
               )
             {
               tested = this.nextTest == 0.0F;
               this.nextTest = NameTags.clock + 0.05F;
               this.occluded = !NameTags.visible(world, this.x, this.y - 0.25, this.z) && !NameTags.visible(world, this.x, this.y + 0.3F, this.z);
            }

            float targetAlpha = !this.occluded ? 1.0F : (this.seeThrough ? wallAlpha : 0.0F);
            if (tested) {
               this.wall.snap(targetAlpha);
            }

            this.wall.target(targetAlpha).update(deltaSeconds);
            this.health(nameTagsModule, deltaSeconds);
            this.seen = false;
            return true;
         }
      }

      private void health(NameTagsModule nameTagsModule, float deltaSeconds) {
         TagCardRenderer.EntityCard card = this.tag;
         if (!nameTagsModule.health.is("Off") && this.entity instanceof LivingEntity living) {
            float maxHealth = Math.max(1.0F, living.getMaxHealth());
            float health = MathHelper.clamp(Float.isNaN(living.getHealth()) ? maxHealth : living.getHealth(), 0.0F, maxHealth);
            float absorption = Math.max(0.0F, living.getAbsorptionAmount());
            if (this.lastHealth >= 0.0F && health < this.lastHealth - 0.01F) {
               this.ghost = Math.max(this.ghost, Math.max(this.bar.value(), this.lastHealth / maxHealth));
               this.ghostHold = NameTags.clock + 0.4F;
               card.hurt = 1.0F;
            }

            if (this.lastHealth < 0.0F) {
               this.bar.snap(health / maxHealth);
            }

            this.lastHealth = health;
            float barValue = this.bar.target(health / maxHealth).update(deltaSeconds);
            if (NameTags.clock > this.ghostHold) {
               this.ghost = Math.max(barValue, this.ghost - deltaSeconds * 1.4F);
            }

            card.hurt = Math.max(0.0F, card.hurt - deltaSeconds / 0.5F);
            card.health = nameTagsModule.health.is("Bar") ? 1 : 2;
            card.bar = barValue;
            card.ghost = this.ghost;
            card.gold = Math.min(1.0F, absorption / maxHealth);
            card.hearts = health + absorption;
            card.absorbing = absorption > 0.0F;
            card.low = health / maxHealth <= 0.3F;
         } else {
            card.health = 0;
         }
      }

      private boolean firstPerson() {
         MinecraftClient client = MinecraftClient.getInstance();
         return this.entity == client.getCameraEntity() && client.options.getPerspective().isFirstPerson();
      }

      void place(float width, float height, NameTagsModule nameTagsModule) {
         this.onScreen = false;
         if (this.firstPerson()) {
            this.presence.snap(0.0F);
         } else {
            float presenceValue = this.presence.value();
            float alpha = presenceValue * this.wall.value() * (this.seeThrough ? 1.0F : 0.62F);
            if (NameTags.project(this.x, this.y + 0.3F, this.z)) {
               float screenX = NameTags.sx(width);
               float screenY = NameTags.sy(height);
               this.onScreen = screenX > -60.0F && screenX < width + 60.0F && screenY > -40.0F && screenY < height + 80.0F;
               if (this.onScreen && !(alpha <= 0.004F) && this.tag.name != null) {
                  TagCardRenderer.measure(this.tag);
                  float dist = NameTags.distance(this.x, this.y, this.z);
                  float scale = nameTagsModule.size.floatValue() * TagStyle.scale(dist, NameTags.focal, nameTagsModule.shrink.floatValue());
                  NameTags.drawables.add(new NameTags.DrawEntry(this.tag, null, screenX, screenY, scale, presenceValue, alpha, dist));
                  float halfWidth = this.tag.width() * scale / 2.0F;
                  this.left = (screenX - halfWidth) / width;
                  this.right = (screenX + halfWidth) / width;
                  this.top = (screenY - TagCardRenderer.height(this.tag) * scale) / height;
                  this.bottom = screenY / height;
                  this.drawnFrame = Renderer.get().frame();
               }
            }
         }
      }
   }

   private static final class ItemPile {
      final TagCardRenderer.ItemCard tag = new TagCardRenderer.ItemCard();
      final Spring presence = new Spring(0.0F, 260.0F, 30.0F);
      final Spring wall = Spring.smooth(1.0F);
      final List<NameTags.PileEntry> entries = new ArrayList<>();
      double x;
      double y;
      double z;
      double top;
      boolean seen;
      float nextTest;
      boolean occluded;
      boolean onScreen;
      int signature;
      int textKey;

      void fill(int clusterIndex, int[] clusterOf, int count, NameTagsModule nameTagsModule) {
         this.entries.clear();

         for (int itemIndex = 0; itemIndex < count; itemIndex++) {
            if (clusterOf[itemIndex] == clusterIndex) {
               ItemStack stack = NameTags.items.get(itemIndex).stack;
               NameTags.PileEntry entry = null;

               for (NameTags.PileEntry existing : this.entries) {
                  if (ItemStack.areItemsAndComponentsEqual(existing.stack, stack)) {
                     entry = existing;
                     break;
                  }
               }

               if (entry == null) {
                  entry = new NameTags.PileEntry(stack);
                  this.entries.add(entry);
               }

               entry.count = entry.count + stack.getCount();
            }
         }

         this.entries
            .sort(
               Comparator.<NameTags.PileEntry>comparingInt(entry -> entry.stack.getRarity().ordinal())
                  .reversed()
                  .thenComparing(Comparator.<NameTags.PileEntry>comparingInt(entry -> entry.count).reversed())
            );
         int signature = 1;

         for (NameTags.PileEntry signatureEntry : this.entries) {
            signature = signature * 31 + ItemStack.hashCode(signatureEntry.stack);
            signature = signature * 31 + signatureEntry.count;
         }

         int textKey = NameTags.textKey(nameTagsModule);
         boolean stale = false;

         for (TagCardRenderer.ItemCard.Row existingRow : this.tag.rows) {
            stale |= existingRow.name.dynamic || existingRow.name.stale();
         }

         if (signature != this.signature || textKey != this.textKey || this.tag.rows.isEmpty() || stale) {
            this.signature = signature;
            this.textKey = textKey;
            this.tag.rows.clear();
            int entryCount = this.entries.size();
            int rowsShown = entryCount <= 4 ? entryCount : 3;
            boolean vanillaFont = nameTagsModule.font.is("Minecraft");

            for (int rowIndex = 0; rowIndex < rowsShown; rowIndex++) {
               NameTags.PileEntry pileEntry = this.entries.get(rowIndex);
               TagCardRenderer.ItemCard.Row row = new TagCardRenderer.ItemCard.Row();
               row.name = TagTextLayout.of(
                     pileEntry.stack.getName(), 8.0F, FontManager.MEDIUM, FontManager.SEMIBOLD, ThemePalette.TEXT, nameTagsModule.teamColours.enabled(), vanillaFont
                  )
                  .truncated(118.0F, FontManager.MEDIUM);
               row.amount = pileEntry.count > 1 ? "×" + TagStyle.count(pileEntry.count) : "";
               row.rarity = NameTags.rarity(pileEntry.stack);
               row.foil = pileEntry.stack.hasGlint();
               this.tag.rows.add(row);
            }

            this.tag.more = entryCount - rowsShown;
         }
      }

      boolean update(ClientWorld world, NameTagsModule nameTagsModule, float deltaSeconds) {
         float presenceValue = this.presence.target(this.seen ? 1.0F : 0.0F).update(AnimationTiming.HOVER.dt(deltaSeconds));
         if (!this.seen && presenceValue <= 0.002F) {
            return false;
         } else {
            float wallAlpha = NameTags.walls(nameTagsModule);
            boolean tested = false;
            if (wallAlpha >= 1.0F) {
               this.occluded = false;
            } else if (this.seen && (this.onScreen || this.nextTest == 0.0F) && NameTags.clock >= this.nextTest && NameTags.takeRays(this.x, this.y, this.z)) {
               tested = this.nextTest == 0.0F;
               this.nextTest = NameTags.clock + 0.05F;
               this.occluded = !NameTags.visible(world, this.x, this.top + 0.2, this.z) && !NameTags.visible(world, this.x, this.y, this.z);
            }

            float targetAlpha = this.occluded ? wallAlpha : 1.0F;
            if (tested) {
               this.wall.snap(targetAlpha);
            }

            this.wall.target(targetAlpha).update(deltaSeconds);
            return true;
         }
      }

      void place(float width, float height, NameTagsModule nameTagsModule) {
         this.onScreen = false;
         if (!this.tag.rows.isEmpty() && NameTags.project(this.x, this.y, this.z)) {
            float screenX = NameTags.sx(width);
            float screenY = NameTags.sy(height);
            this.onScreen = screenX >= -80.0F && screenX <= width + 80.0F && screenY >= -60.0F && screenY <= height + 120.0F;
            float presenceValue = this.presence.value();
            float alpha = presenceValue * this.wall.value();
            if (this.onScreen && !(alpha <= 0.004F)) {
               TagCardRenderer.measure(this.tag);
               float dist = NameTags.distance(this.x, this.y, this.z);
               float scale = nameTagsModule.size.floatValue() * TagStyle.scale(dist, NameTags.focal, nameTagsModule.shrink.floatValue());
               NameTags.drawables.add(new NameTags.DrawEntry(null, this.tag, screenX, screenY, scale, presenceValue, alpha, dist));
            }
         }
      }
   }

   private record DrawEntry(
      @Nullable TagCardRenderer.EntityCard entity, @Nullable TagCardRenderer.ItemCard item, float x, float y, float scale, float presence, float alpha, float distance
   ) {
      void draw(Canvas worldCanvas, TagCardRenderer.Style style, float opacity) {
         float presenceValue = this.presence;
         worldCanvas.push();
         worldCanvas.translate(this.x, this.y + (1.0F - presenceValue) * 4.0F * this.scale);
         worldCanvas.scale(this.scale * (0.9F + 0.1F * presenceValue));
         worldCanvas.pushAlpha(this.alpha);
         if (this.entity != null) {
            TagCardRenderer.draw(worldCanvas, this.entity, style, opacity);
         } else if (this.item != null) {
            TagCardRenderer.draw(worldCanvas, this.item, style, opacity, NameTags.clock);
         }

         worldCanvas.popAlpha();
         worldCanvas.pop();
      }
   }

   private static final class ItemSample {
      ItemStack stack = ItemStack.EMPTY;
      double x;
      double y;
      double z;
      double distance2;
   }

   private static final class PileEntry {
      final ItemStack stack;
      int count;

      PileEntry(ItemStack stack) {
         this.stack = stack;
      }
   }
}
