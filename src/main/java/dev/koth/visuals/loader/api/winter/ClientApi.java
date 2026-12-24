package dev.koth.visuals.loader.api.winter;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.util.math.MatrixStack.Entry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.HeldItemContext;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.DefaultFramebufferSet;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.player.hand.SwingStyle;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.hud.music.lyrics.Lyrics;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.Font;
import dev.koth.visuals.module.impl.cosmetics.skins3d.PoseFrame;
import dev.koth.visuals.client.sound.UiSound;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public interface ClientApi {

   void weatherSoundsStop();

   void uwuVoiceStop(MinecraftClient menuPressed);

   List textLayoutWrap(Font font, String text, float size, float maxWidth, float letterSpacing);

   int themeTint(int color);

   String textLayoutEllipsize(Font font, String text, float size, float maxWidth, float letterSpacing);

   void translationsPause();

   void translationsResume();

   void uiSoundsPlay(UiSound uiSound);

   boolean irisCompatInUse();

   boolean rotationManagerActive();

   int themeGeneration();

   boolean livePreviewHidesHud();

   void uiSoundsPlayWith(UiSound uiSound, float pitch, float volume);

   int themeAccent();

   String translationsTr(String text);

   LivingEntity silentAuraTarget();

   GpuBuffer themeUniforms();

   Vec3d rotationManagerLook(ClientPlayerEntity player);

   InputStream resourceAccessOpen(String text) throws java.io.IOException;

   void uiSoundsPlayWith(UiSound uiSound, float pitch);

   void crosshairReset();

   float tagStyleLightness(int color);

   int tagStyleReadable(int color, int background);

   boolean livePreviewShowsYou(Module module);

   void rolesFontCamera(Canvas canvas, float x, float y, float size, int color);

   CharSequence translationsDisplay(CharSequence display);

   int themeFollow(int color);

   float tagStyleClamp01(float progressValue);

   float espShapesSmoothstep(float lowerEdge, float upperEdge, float x);

   float espShapesEaseOut(float lock);

   float espShapesGhostRadius(float scale);

   float espShapesCircleRadius(float scale);

   float espShapesCircleHeight(float angle);

   float espShapesEaseOutBack(float lock);

   float espShapesMarkerSize(float scale);

   float espShapesCrystalRadius(float scale);

   Vector3f espShapesCrystal(int index, float spin, float radius, float bob, Quaternionf rotation, Vector3f out);

   float espShapesOrbitRadius(float scale);

   void espShapesOrbitAxes(float lean, float roll, float clock, Vector3f axisU, Vector3f axisV);

   float espShapesSquareSize(float scale);

   float espShapesSquareBreath(float clock);

   float espShapesSquareCorners(float clock);

   float espShapesSquareTurn(float clock);

   float espShapesSquareInnerTurn(float clock);

   float espShapesSquareInner(float clock);

   float espShapesHelixRadius(float scale);

   float espShapesFocusMargin(float radius);

   float espShapesFocusSnap(float lock);

   float espShapesFocusBreath(float clock);

   float espShapesFocusArms(float clock);

   float espShapesPulseReach(float scale);

   float espShapesPulseAge(int beatIndex, float clock);

   float espShapesPulseFade(float age);

   float espShapesPulseSpread(float age);

   float espShapesPulseSwell(float clock);

   float espShapesPulseHeart(float scale);

   float espShapesSparkleRadius(float scale);

   float espShapesSparkle(int index, float clock, float seed, float radius, float rise, Vector3f out);

   void handMovementSetPreview(ItemStack stack);

   void handMovementSetDemoSwing(boolean swing);

   void handMovementSetDemoWalk(boolean walk);

   float[] handMovementShown(Hand grabbed);

   boolean handMovementDemoSwing();

   boolean handMovementDemoWalk();

   void handMovementHitOnce();

   Hand handMovementLastSwung();

   boolean handMovementSwingingWithin(Hand handMovementLastSwung, float windowSeconds);

   float handMovementSwingSeconds(Hand handMovementLastSwung);

   double handMovementClock();

   void handMovementSwingAt(Hand hand, boolean arm, double progress, SwingStyle.SwingTransform swingTransform);

   float radianceRendererHandLight(float[] palette);

   void rolesFontCameraShadow(Canvas canvas, float x, float y, float size, int color);

   void jumpCirclesClear();

   boolean handMovementSwingsOwned();

   void handMovementArmPose(MatrixStack matrices, Hand hand, int side, float equipProgress);

   Matrix4f handMovementPlacement(Hand hand, int side, float equipProgress, Matrix4f matrix4f);

   void swingControllerReset();

   void swordSoundsPlay(String text, float volume, float pitch);

   boolean swingControllerHeld();

   void handMovementFrame();

   void handMovementBeginHands(MatrixStack matrices, float tickDelta, ClientPlayerEntity player);

   float handMovementSwayPitch(float pitchDegrees);

   float handMovementSwayYaw(float yawDegrees);

   ItemStack handMovementPreview(Hand hand);

   float handMovementStudioLowered(ItemStack heldStack);

   void handMovementTraceLowered(float heldEquipProgress);

   boolean handMovementEmptyHandShown();

   float handMovementEquip(Hand hand, float equipProgress);

   void handMovementPlace(MatrixStack matrices, Hand hand, int side);

   boolean firstPersonSwordRender(
      AbstractClientPlayerEntity player,
      Hand hand,
      ItemStack stack,
      float attack,
      float equip,
      float partialTick,
      MatrixStack poses,
      OrderedRenderCommandQueue collector,
      int light,
      EntityRenderManager dispatcher
   );

   boolean handMovementSwingItem(MatrixStack matrices, Hand hand, int side);

   boolean handMovementCooldownDip();

   boolean handMovementInstantSwitch();

   void handMovementOnSwing(Hand hand, int swingTicks);

   void swingControllerOnSwing();

   void jumpCirclesRender();

   void jumpCirclesOnJump(LivingEntity living);

   void jumpCirclesBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice);

   void swingControllerOnAttack(PlayerEntity playerEntity, Entity entity);

   boolean swingControllerMutes(RegistryEntry soundEventRegistryEntry, double x, double y, double z);

   void swingControllerAttackStarts();

   void swingControllerAttackSwings();

   void rolesPrefixDecorate(Entity entity, EntityRenderState returnValue);

   void nameTagsExtract(Entity entity, EntityRenderState returnValue);

   void nameTagsRender();

   boolean nameTagsShowOwn(LivingEntity living);

   boolean nameTagsCapture(EntityRenderState entityRenderState, MatrixStack matrices);

   void livePreviewPose(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState);

   void radianceRendererExtract(Entity entity, EntityRenderState returnValue);

   OrderedRenderCommandQueue radianceRendererCollector(EntityRenderState state, OrderedRenderCommandQueue queue);

   OrderedRenderCommandQueue radianceRendererHandCollector(OrderedRenderCommandQueue orderedRenderCommandQueue);

   void radianceRendererDrawHandMask();

   void radianceRendererHudProjection(int width, int height, float fovDegrees);

   void radianceRendererComposite();

   void radianceRendererSubmittingItem(ItemStack stack);

   void radianceRendererBeginFrame(Matrix4f viewMatrix, Matrix4f projectionMatrix);

   void radianceRendererEndLevel();

   VertexConsumer radianceRendererMaskBuffer(int packedSlot, RenderLayer renderLayer);

   Text rolesPrefixTab(PlayerListEntry playerListEntry, Text returnValue);

   void shockwaveWavesOnLand(Entity entity, double fallDistance);

   void shockwaveWavesOnStep(Entity entity);

   void shockwaveWavesRender(boolean enabled);

   void shockwaveWavesBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice);

   void shockwaveWavesOnBlast(Vec3d center, float strength);

   void silentAuraTick(MinecraftClient client);

   void silentAuraAttackTick(MinecraftClient client);

   void silentAuraEndTick(MinecraftClient client);

   void auraMarkerRender();

   void auraMarkerBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice);

   void rotationManagerSetWorldPass(boolean worldPass);

   float rotationManagerSentYaw(float amount);

   float rotationManagerSentPitch(float pitch);

   void rotationManagerPose(LivingEntity living, LivingEntityRenderState livingEntityRenderState, float partialTick);

   void rotationManagerServerHasView(ClientPlayerEntity player);

   Vec2f inputCorrectorMoveVector(PlayerInput inputCorrectorCorrect);

   float rotationManagerPacketViewYaw(ClientPlayerEntity player, float amount);

   void rotationManagerServerHasItemView(ClientPlayerEntity player);

   void velocityMovementBeforeMovement(MinecraftClient client);

   PlayerInput velocityMovementShapeInput(PlayerInput playerInput);

   void translationsBind(Supplier supplier);

   void nameTagsClear();

   String tagStyleHearts(float health);

   boolean rolesFontDrawn(Style style, int color);

   boolean profilePhotoDraw(Canvas canvas, float x, float y, float size, float alpha, int color);

   void translationsFrame();

   void themeFrame(float deltaSeconds);

   void frameProfilerFrame();

   void themeWriteLogo(ByteBuffer frameStaging, int width);

   ByteBuffer resourceAccessDirect(String text) throws java.io.IOException;

   void shockwaveWavesClear();

   float uwuVoiceSincePlayed();

   Vector3f skinArmPosePalm(PoseFrame frame, int fingerIndex, float fingerLength, Vector3f out);

   void skinArmPoseReach(PoseFrame poseFrame, int fingerIndex, Vector3f vector3f, float length, Vector3f hint, float weight);

   Vector3f skinArmPoseAngles(Quaternionf mul, Vector3f out);

   Lyrics lrcParserParse(String text);

   int worldTimeSelectedTime(String name, int fallbackTicks);

   long worldTimeVisualTime(long dayTime, int timeOfDay);

   void perfStatsOnClick(int mouseButton);

   String translationsPlural(double count, String singular, String plural);

   int cuteWorldNature(int color, String name);

   boolean capeRendererActive();

   void capeRendererSubmit(BipedEntityModel model, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, int overlay);

   boolean weatherAtmosphereHideVanillaClouds();

   boolean cuteSkinCacheApplies(LivingEntityRenderState livingEntityRenderState);

   Identifier cuteSkinCacheTexture(Identifier id, LivingEntityRenderState livingEntityRenderState, EntityModel model);

   void cuteSkinCacheClear();

   boolean swordHudUpdate(ItemRenderState itemRenderState, ItemStack stack, ItemDisplayContext itemDisplayContext, HeldItemContext heldItemContext);

   void nameTagsBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void worldProjectionBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void weatherSurfaceRenderAfterLevel();

   void weatherParticlesRenderAfterLevel();

   void weatherAtmosphereCapture(Matrix4f viewMatrix, Matrix4f projectionMatrix);

   void weatherSurfaceCapture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void weatherParticlesCapture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void weatherAtmosphereAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice);

   void weatherSurfaceAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice);

   void weatherParticlesAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice);


   void blockOutlineRendererAfterBreak(BlockPos pos, boolean returnValueZ);

   void blockOutlineRendererAfterUse(BlockHitResult blockHitResult, ActionResult returnValue);

   void blockOutlineRendererBeforeBreak(BlockPos pos);

   void blockOutlineRendererBeforeUse(BlockHitResult blockHitResult);

   void blockOutlineRendererBeginFrame(Matrix4fc projectionMatrix);

   void blockOutlineRendererExtract(OutlineRenderState outlineRenderState);

   boolean blockOutlineRendererRender(boolean translucent, Vec3d pos);

   void bokehBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void bokehRender();

   void cyberspaceBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice);

   boolean cyberspaceHidesClouds();

   void cyberspaceRender();

   void cyberspaceSky(SkyRenderState skyRenderState);

   boolean fireSpriteRecolorActive();

   void lowFireRendererRender(boolean render);

   boolean lowFireRendererRenderEntityFlame(Entry entry, VertexConsumerProvider vertexConsumerProvider, EntityRenderState entityRenderState, Quaternionf quaternionf);

   boolean lowFireRendererReplacesOverlay();

   float lowFireRendererVanillaDrop();

   void mistStateBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix);

   void mistStateRender();
}
