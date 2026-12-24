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
import dev.koth.visuals.loader.fabric.ModuleHost;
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

public final class ClientBridge {

   public static void weatherSoundsStop() {
      ((ClientApi)ModuleHost.current("client")).weatherSoundsStop();
   }

   public static void uwuVoiceStop(MinecraftClient menuPressed) {
      ((ClientApi)ModuleHost.current("client")).uwuVoiceStop(menuPressed);
   }

   public static List textLayoutWrap(Font font, String text, float big, float maxWidth, float letterSpacing) {
      return ((ClientApi)ModuleHost.current("client")).textLayoutWrap(font, text, big, maxWidth, letterSpacing);
   }

   public static int themeTint(int hsv) {
      return ((ClientApi)ModuleHost.current("client")).themeTint(hsv);
   }

   public static String textLayoutEllipsize(Font font, String text, float size, float maxWidth, float letterSpacing) {
      return ((ClientApi)ModuleHost.current("client")).textLayoutEllipsize(font, text, size, maxWidth, letterSpacing);
   }

   public static void translationsPause() {
      ((ClientApi)ModuleHost.current("client")).translationsPause();
   }

   public static void translationsResume() {
      ((ClientApi)ModuleHost.current("client")).translationsResume();
   }

   public static void uiSoundsPlay(UiSound uiSound) {
      ((ClientApi)ModuleHost.current("client")).uiSoundsPlay(uiSound);
   }

   public static boolean irisCompatInUse() {
      return ((ClientApi)ModuleHost.current("client")).irisCompatInUse();
   }

   public static boolean rotationManagerActive() {
      return ((ClientApi)ModuleHost.current("client")).rotationManagerActive();
   }

   public static int themeGeneration() {
      return ((ClientApi)ModuleHost.current("client")).themeGeneration();
   }

   public static boolean livePreviewHidesHud() {
      return ((ClientApi)ModuleHost.current("client")).livePreviewHidesHud();
   }

   public static void uiSoundsPlayWith(UiSound uiSound, float normalized, float floatValue) {
      ((ClientApi)ModuleHost.current("client")).uiSoundsPlayWith(uiSound, normalized, floatValue);
   }

   public static int themeAccent() {
      return ((ClientApi)ModuleHost.current("client")).themeAccent();
   }

   public static String translationsTr(String text) {
      return ((ClientApi)ModuleHost.current("client")).translationsTr(text);
   }

   public static LivingEntity silentAuraTarget() {
      return ((ClientApi)ModuleHost.current("client")).silentAuraTarget();
   }

   public static GpuBuffer themeUniforms() {
      return ((ClientApi)ModuleHost.current("client")).themeUniforms();
   }

   public static Vec3d rotationManagerLook(ClientPlayerEntity player) {
      return ((ClientApi)ModuleHost.current("client")).rotationManagerLook(player);
   }

   public static InputStream resourceAccessOpen(String text) throws java.io.IOException {
      return ((ClientApi)ModuleHost.current("client")).resourceAccessOpen(text);
   }

   public static void uiSoundsPlayWith(UiSound uiSound, float normalized) {
      ((ClientApi)ModuleHost.current("client")).uiSoundsPlayWith(uiSound, normalized);
   }

   public static void crosshairReset() {
      ((ClientApi)ModuleHost.current("client")).crosshairReset();
   }

   public static float tagStyleLightness(int readable) {
      return ((ClientApi)ModuleHost.current("client")).tagStyleLightness(readable);
   }

   public static int tagStyleReadable(int readable, int themeTint) {
      return ((ClientApi)ModuleHost.current("client")).tagStyleReadable(readable, themeTint);
   }

   public static boolean livePreviewShowsYou(Module module) {
      return ((ClientApi)ModuleHost.current("client")).livePreviewShowsYou(module);
   }

   public static void rolesFontCamera(Canvas canvas, float x, float centerY, float size, int color) {
      ((ClientApi)ModuleHost.current("client")).rolesFontCamera(canvas, x, centerY, size, color);
   }

   public static CharSequence translationsDisplay(CharSequence display) {
      return ((ClientApi)ModuleHost.current("client")).translationsDisplay(display);
   }

   public static int themeFollow(int defaultValue) {
      return ((ClientApi)ModuleHost.current("client")).themeFollow(defaultValue);
   }

   public static float tagStyleClamp01(float progress) {
      return ((ClientApi)ModuleHost.current("client")).tagStyleClamp01(progress);
   }

   public static float espShapesSmoothstep(float lockAmount, float upperEdge, float x) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSmoothstep(lockAmount, upperEdge, x);
   }

   public static float espShapesEaseOut(float lock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesEaseOut(lock);
   }

   public static float espShapesGhostRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesGhostRadius(size);
   }

   public static float espShapesCircleRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesCircleRadius(size);
   }

   public static float espShapesCircleHeight(float angle) {
      return ((ClientApi)ModuleHost.current("client")).espShapesCircleHeight(angle);
   }

   public static float espShapesEaseOutBack(float lock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesEaseOutBack(lock);
   }

   public static float espShapesMarkerSize(float height) {
      return ((ClientApi)ModuleHost.current("client")).espShapesMarkerSize(height);
   }

   public static float espShapesCrystalRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesCrystalRadius(size);
   }

   public static Vector3f espShapesCrystal(int i, float clock, float radius, float halfHeight, Quaternionf turn, Vector3f place) {
      return ((ClientApi)ModuleHost.current("client")).espShapesCrystal(i, clock, radius, halfHeight, turn, place);
   }

   public static float espShapesOrbitRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesOrbitRadius(size);
   }

   public static void espShapesOrbitAxes(float dirX, float dirZ, float clock, Vector3f vector, Vector3f otherVector) {
      ((ClientApi)ModuleHost.current("client")).espShapesOrbitAxes(dirX, dirZ, clock, vector, otherVector);
   }

   public static float espShapesSquareSize(float height) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareSize(height);
   }

   public static float espShapesSquareBreath(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareBreath(clock);
   }

   public static float espShapesSquareCorners(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareCorners(clock);
   }

   public static float espShapesSquareTurn(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareTurn(clock);
   }

   public static float espShapesSquareInnerTurn(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareInnerTurn(clock);
   }

   public static float espShapesSquareInner(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSquareInner(clock);
   }

   public static float espShapesHelixRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesHelixRadius(size);
   }

   public static float espShapesFocusMargin(float radius) {
      return ((ClientApi)ModuleHost.current("client")).espShapesFocusMargin(radius);
   }

   public static float espShapesFocusSnap(float lock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesFocusSnap(lock);
   }

   public static float espShapesFocusBreath(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesFocusBreath(clock);
   }

   public static float espShapesFocusArms(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesFocusArms(clock);
   }

   public static float espShapesPulseReach(float height) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseReach(height);
   }

   public static float espShapesPulseAge(int ring, float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseAge(ring, clock);
   }

   public static float espShapesPulseFade(float age) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseFade(age);
   }

   public static float espShapesPulseSpread(float age) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseSpread(age);
   }

   public static float espShapesPulseSwell(float clock) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseSwell(clock);
   }

   public static float espShapesPulseHeart(float height) {
      return ((ClientApi)ModuleHost.current("client")).espShapesPulseHeart(height);
   }

   public static float espShapesSparkleRadius(float size) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSparkleRadius(size);
   }

   public static float espShapesSparkle(int i, float clock, float seed, float radius, float height, Vector3f vector3f) {
      return ((ClientApi)ModuleHost.current("client")).espShapesSparkle(i, clock, seed, radius, height, vector3f);
   }

   public static void handMovementSetPreview(ItemStack stack) {
      ((ClientApi)ModuleHost.current("client")).handMovementSetPreview(stack);
   }

   public static void handMovementSetDemoSwing(boolean handMovementDemoSwing) {
      ((ClientApi)ModuleHost.current("client")).handMovementSetDemoSwing(handMovementDemoSwing);
   }

   public static void handMovementSetDemoWalk(boolean handMovementDemoWalk) {
      ((ClientApi)ModuleHost.current("client")).handMovementSetDemoWalk(handMovementDemoWalk);
   }

   public static float[] handMovementShown(Hand grabbed) {
      return ((ClientApi)ModuleHost.current("client")).handMovementShown(grabbed);
   }

   public static boolean handMovementDemoSwing() {
      return ((ClientApi)ModuleHost.current("client")).handMovementDemoSwing();
   }

   public static boolean handMovementDemoWalk() {
      return ((ClientApi)ModuleHost.current("client")).handMovementDemoWalk();
   }

   public static void handMovementHitOnce() {
      ((ClientApi)ModuleHost.current("client")).handMovementHitOnce();
   }

   public static Hand handMovementLastSwung() {
      return ((ClientApi)ModuleHost.current("client")).handMovementLastSwung();
   }

   public static boolean handMovementSwingingWithin(Hand handMovementLastSwung, float reach) {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwingingWithin(handMovementLastSwung, reach);
   }

   public static float handMovementSwingSeconds(Hand handMovementLastSwung) {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwingSeconds(handMovementLastSwung);
   }

   public static double handMovementClock() {
      return ((ClientApi)ModuleHost.current("client")).handMovementClock();
   }

   public static void handMovementSwingAt(Hand hand, boolean swungArm, double progress, SwingStyle.SwingTransform swingTransform) {
      ((ClientApi)ModuleHost.current("client")).handMovementSwingAt(hand, swungArm, progress, swingTransform);
   }

   public static float radianceRendererHandLight(float[] radiance) {
      return ((ClientApi)ModuleHost.current("client")).radianceRendererHandLight(radiance);
   }

   public static void rolesFontCameraShadow(Canvas canvas, float x, float centerY, float size, int withAlpha) {
      ((ClientApi)ModuleHost.current("client")).rolesFontCameraShadow(canvas, x, centerY, size, withAlpha);
   }

   public static void jumpCirclesClear() {
      ((ClientApi)ModuleHost.current("client")).jumpCirclesClear();
   }

   public static boolean handMovementSwingsOwned() {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwingsOwned();
   }

   public static void handMovementArmPose(MatrixStack matrices, Hand hand, int side, float equipProgress) {
      ((ClientApi)ModuleHost.current("client")).handMovementArmPose(matrices, hand, side, equipProgress);
   }

   public static Matrix4f handMovementPlacement(Hand hand, int side, float equipProgress, Matrix4f matrix4f) {
      return ((ClientApi)ModuleHost.current("client")).handMovementPlacement(hand, side, equipProgress, matrix4f);
   }

   public static void swingControllerReset() {
      ((ClientApi)ModuleHost.current("client")).swingControllerReset();
   }

   public static void swordSoundsPlay(String name, float volume, float pitch) {
      ((ClientApi)ModuleHost.current("client")).swordSoundsPlay(name, volume, pitch);
   }

   public static boolean swingControllerHeld() {
      return ((ClientApi)ModuleHost.current("client")).swingControllerHeld();
   }

   public static void handMovementFrame() {
      ((ClientApi)ModuleHost.current("client")).handMovementFrame();
   }

   public static void handMovementBeginHands(MatrixStack matrices, float tickDelta, ClientPlayerEntity player) {
      ((ClientApi)ModuleHost.current("client")).handMovementBeginHands(matrices, tickDelta, player);
   }

   public static float handMovementSwayPitch(float pitchDegrees) {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwayPitch(pitchDegrees);
   }

   public static float handMovementSwayYaw(float yawDegrees) {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwayYaw(yawDegrees);
   }

   public static ItemStack handMovementPreview(Hand hand) {
      return ((ClientApi)ModuleHost.current("client")).handMovementPreview(hand);
   }

   public static float handMovementStudioLowered(ItemStack heldStack) {
      return ((ClientApi)ModuleHost.current("client")).handMovementStudioLowered(heldStack);
   }

   public static void handMovementTraceLowered(float heldEquipProgress) {
      ((ClientApi)ModuleHost.current("client")).handMovementTraceLowered(heldEquipProgress);
   }

   public static boolean handMovementEmptyHandShown() {
      return ((ClientApi)ModuleHost.current("client")).handMovementEmptyHandShown();
   }

   public static float handMovementEquip(Hand hand, float heldEquipProgress) {
      return ((ClientApi)ModuleHost.current("client")).handMovementEquip(hand, heldEquipProgress);
   }

   public static void handMovementPlace(MatrixStack matrices, Hand hand, int armSide) {
      ((ClientApi)ModuleHost.current("client")).handMovementPlace(matrices, hand, armSide);
   }

   public static boolean firstPersonSwordRender(
      AbstractClientPlayerEntity player,
      Hand hand,
      ItemStack stack,
      float swingProgress,
      float heldEquipProgress,
      float tickDelta,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      int light,
      EntityRenderManager renderManager
   ) {
      return ((ClientApi)ModuleHost.current("client")).firstPersonSwordRender(player, hand, stack, swingProgress, heldEquipProgress, tickDelta, matrices, queue, light, renderManager);
   }

   public static boolean handMovementSwingItem(MatrixStack matrices, Hand hand, int armSide) {
      return ((ClientApi)ModuleHost.current("client")).handMovementSwingItem(matrices, hand, armSide);
   }

   public static boolean handMovementCooldownDip() {
      return ((ClientApi)ModuleHost.current("client")).handMovementCooldownDip();
   }

   public static boolean handMovementInstantSwitch() {
      return ((ClientApi)ModuleHost.current("client")).handMovementInstantSwitch();
   }

   public static void handMovementOnSwing(Hand hand, int kothv$swingDuration) {
      ((ClientApi)ModuleHost.current("client")).handMovementOnSwing(hand, kothv$swingDuration);
   }

   public static void swingControllerOnSwing() {
      ((ClientApi)ModuleHost.current("client")).swingControllerOnSwing();
   }

   public static void jumpCirclesRender() {
      ((ClientApi)ModuleHost.current("client")).jumpCirclesRender();
   }

   public static void jumpCirclesOnJump(LivingEntity living) {
      ((ClientApi)ModuleHost.current("client")).jumpCirclesOnJump(living);
   }

   public static void jumpCirclesBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).jumpCirclesBeginFrame(camera, matrix, otherMatrix, gpuBufferSlice);
   }

   public static void swingControllerOnAttack(PlayerEntity playerEntity, Entity entity) {
      ((ClientApi)ModuleHost.current("client")).swingControllerOnAttack(playerEntity, entity);
   }

   public static boolean swingControllerMutes(RegistryEntry soundEventRegistryEntry, double x, double y, double z) {
      return ((ClientApi)ModuleHost.current("client")).swingControllerMutes(soundEventRegistryEntry, x, y, z);
   }

   public static void swingControllerAttackStarts() {
      ((ClientApi)ModuleHost.current("client")).swingControllerAttackStarts();
   }

   public static void swingControllerAttackSwings() {
      ((ClientApi)ModuleHost.current("client")).swingControllerAttackSwings();
   }

   public static void rolesPrefixDecorate(Entity entity, EntityRenderState returnValue) {
      ((ClientApi)ModuleHost.current("client")).rolesPrefixDecorate(entity, returnValue);
   }

   public static void nameTagsExtract(Entity entity, EntityRenderState returnValue) {
      ((ClientApi)ModuleHost.current("client")).nameTagsExtract(entity, returnValue);
   }

   public static void nameTagsRender() {
      ((ClientApi)ModuleHost.current("client")).nameTagsRender();
   }

   public static boolean nameTagsShowOwn(LivingEntity living) {
      return ((ClientApi)ModuleHost.current("client")).nameTagsShowOwn(living);
   }

   public static boolean nameTagsCapture(EntityRenderState entityRenderState, MatrixStack matrices) {
      return ((ClientApi)ModuleHost.current("client")).nameTagsCapture(entityRenderState, matrices);
   }

   public static void livePreviewPose(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState) {
      ((ClientApi)ModuleHost.current("client")).livePreviewPose(playerLikeEntity, playerEntityRenderState);
   }

   public static void radianceRendererExtract(Entity entity, EntityRenderState returnValue) {
      ((ClientApi)ModuleHost.current("client")).radianceRendererExtract(entity, returnValue);
   }

   public static OrderedRenderCommandQueue radianceRendererCollector(EntityRenderState state, OrderedRenderCommandQueue queue) {
      return ((ClientApi)ModuleHost.current("client")).radianceRendererCollector(state, queue);
   }

   public static OrderedRenderCommandQueue radianceRendererHandCollector(OrderedRenderCommandQueue orderedRenderCommandQueue) {
      return ((ClientApi)ModuleHost.current("client")).radianceRendererHandCollector(orderedRenderCommandQueue);
   }

   public static void radianceRendererDrawHandMask() {
      ((ClientApi)ModuleHost.current("client")).radianceRendererDrawHandMask();
   }

   public static void radianceRendererHudProjection(int width, int height, float fovDegrees) {
      ((ClientApi)ModuleHost.current("client")).radianceRendererHudProjection(width, height, fovDegrees);
   }

   public static void radianceRendererComposite() {
      ((ClientApi)ModuleHost.current("client")).radianceRendererComposite();
   }

   public static void radianceRendererSubmittingItem(ItemStack stack) {
      ((ClientApi)ModuleHost.current("client")).radianceRendererSubmittingItem(stack);
   }

   public static void radianceRendererBeginFrame(Matrix4f matrix, Matrix4f otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).radianceRendererBeginFrame(matrix, otherMatrix);
   }

   public static void radianceRendererEndLevel() {
      ((ClientApi)ModuleHost.current("client")).radianceRendererEndLevel();
   }

   public static VertexConsumer radianceRendererMaskBuffer(int packedSlot, RenderLayer renderLayer) {
      return ((ClientApi)ModuleHost.current("client")).radianceRendererMaskBuffer(packedSlot, renderLayer);
   }

   public static Text rolesPrefixTab(PlayerListEntry playerListEntry, Text returnValue) {
      return ((ClientApi)ModuleHost.current("client")).rolesPrefixTab(playerListEntry, returnValue);
   }

   public static void shockwaveWavesOnLand(Entity entity, double fallDistance) {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesOnLand(entity, fallDistance);
   }

   public static void shockwaveWavesOnStep(Entity entity) {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesOnStep(entity);
   }

   public static void shockwaveWavesRender(boolean enabled) {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesRender(enabled);
   }

   public static void shockwaveWavesBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesBeginFrame(camera, matrix, otherMatrix, gpuBufferSlice);
   }

   public static void shockwaveWavesOnBlast(Vec3d center, float radius) {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesOnBlast(center, radius);
   }

   public static void silentAuraTick(MinecraftClient client) {
      ((ClientApi)ModuleHost.current("client")).silentAuraTick(client);
   }

   public static void silentAuraAttackTick(MinecraftClient client) {
      ((ClientApi)ModuleHost.current("client")).silentAuraAttackTick(client);
   }

   public static void silentAuraEndTick(MinecraftClient client) {
      ((ClientApi)ModuleHost.current("client")).silentAuraEndTick(client);
   }

   public static void auraMarkerRender() {
      ((ClientApi)ModuleHost.current("client")).auraMarkerRender();
   }

   public static void auraMarkerBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).auraMarkerBeginFrame(camera, matrix, otherMatrix, gpuBufferSlice);
   }

   public static void rotationManagerSetWorldPass(boolean worldPass) {
      ((ClientApi)ModuleHost.current("client")).rotationManagerSetWorldPass(worldPass);
   }

   public static float rotationManagerSentYaw(float yaw) {
      return ((ClientApi)ModuleHost.current("client")).rotationManagerSentYaw(yaw);
   }

   public static float rotationManagerSentPitch(float pitch) {
      return ((ClientApi)ModuleHost.current("client")).rotationManagerSentPitch(pitch);
   }

   public static void rotationManagerPose(LivingEntity living, LivingEntityRenderState livingEntityRenderState, float partialTick) {
      ((ClientApi)ModuleHost.current("client")).rotationManagerPose(living, livingEntityRenderState, partialTick);
   }

   public static void rotationManagerServerHasView(ClientPlayerEntity player) {
      ((ClientApi)ModuleHost.current("client")).rotationManagerServerHasView(player);
   }

   public static Vec2f inputCorrectorMoveVector(PlayerInput inputCorrectorCorrect) {
      return ((ClientApi)ModuleHost.current("client")).inputCorrectorMoveVector(inputCorrectorCorrect);
   }

   public static float rotationManagerPacketViewYaw(ClientPlayerEntity player, float yaw) {
      return ((ClientApi)ModuleHost.current("client")).rotationManagerPacketViewYaw(player, yaw);
   }

   public static void rotationManagerServerHasItemView(ClientPlayerEntity player) {
      ((ClientApi)ModuleHost.current("client")).rotationManagerServerHasItemView(player);
   }

   public static void velocityMovementBeforeMovement(MinecraftClient client) {
      ((ClientApi)ModuleHost.current("client")).velocityMovementBeforeMovement(client);
   }

   public static PlayerInput velocityMovementShapeInput(PlayerInput playerInput) {
      return ((ClientApi)ModuleHost.current("client")).velocityMovementShapeInput(playerInput);
   }

   public static void translationsBind(Supplier supplier) {
      ((ClientApi)ModuleHost.current("client")).translationsBind(supplier);
   }

   public static void nameTagsClear() {
      ((ClientApi)ModuleHost.current("client")).nameTagsClear();
   }

   public static String tagStyleHearts(float hearts) {
      return ((ClientApi)ModuleHost.current("client")).tagStyleHearts(hearts);
   }

   public static boolean rolesFontDrawn(Style style, int cp) {
      return ((ClientApi)ModuleHost.current("client")).rolesFontDrawn(style, cp);
   }

   public static boolean profilePhotoDraw(Canvas canvas, float deltaCenterX, float deltaCenterY, float photoSize, float alpha, int withAlpha) {
      return ((ClientApi)ModuleHost.current("client")).profilePhotoDraw(canvas, deltaCenterX, deltaCenterY, photoSize, alpha, withAlpha);
   }

   public static void translationsFrame() {
      ((ClientApi)ModuleHost.current("client")).translationsFrame();
   }

   public static void themeFrame(float deltaSeconds) {
      ((ClientApi)ModuleHost.current("client")).themeFrame(deltaSeconds);
   }

   public static void frameProfilerFrame() {
      ((ClientApi)ModuleHost.current("client")).frameProfilerFrame();
   }

   public static void themeWriteLogo(ByteBuffer frameStaging, int width) {
      ((ClientApi)ModuleHost.current("client")).themeWriteLogo(frameStaging, width);
   }

   public static ByteBuffer resourceAccessDirect(String text) throws java.io.IOException {
      return ((ClientApi)ModuleHost.current("client")).resourceAccessDirect(text);
   }

   public static void shockwaveWavesClear() {
      ((ClientApi)ModuleHost.current("client")).shockwaveWavesClear();
   }

   public static float uwuVoiceSincePlayed() {
      return ((ClientApi)ModuleHost.current("client")).uwuVoiceSincePlayed();
   }

   public static Vector3f skinArmPosePalm(PoseFrame frame, int rightArm, float fingerLength, Vector3f out) {
      return ((ClientApi)ModuleHost.current("client")).skinArmPosePalm(frame, rightArm, fingerLength, out);
   }

   public static void skinArmPoseReach(PoseFrame frame, int arm, Vector3f vector, float length, Vector3f otherVector, float crouchAmount) {
      ((ClientApi)ModuleHost.current("client")).skinArmPoseReach(frame, arm, vector, length, otherVector, crouchAmount);
   }

   public static Vector3f skinArmPoseAngles(Quaternionf mul, Vector3f out) {
      return ((ClientApi)ModuleHost.current("client")).skinArmPoseAngles(mul, out);
   }

   public static Lyrics lrcParserParse(String text) {
      return ((ClientApi)ModuleHost.current("client")).lrcParserParse(text);
   }

   public static int worldTimeSelectedTime(String name, int intValue) {
      return ((ClientApi)ModuleHost.current("client")).worldTimeSelectedTime(name, intValue);
   }

   public static long worldTimeVisualTime(long returnValueJ, int selectedTime) {
      return ((ClientApi)ModuleHost.current("client")).worldTimeVisualTime(returnValueJ, selectedTime);
   }

   public static String translationsPlural(int count, String one, String many) {
      return count == 1 ? one : many;
   }

   public static void perfStatsOnClick(int button) {
      ((ClientApi)ModuleHost.current("client")).perfStatsOnClick(button);
   }

   public static int cuteWorldNature(int returnValueI, String name) {
      return ((ClientApi)ModuleHost.current("client")).cuteWorldNature(returnValueI, name);
   }

   public static boolean capeRendererActive() {
      return ((ClientApi)ModuleHost.current("client")).capeRendererActive();
   }

   public static void capeRendererSubmit(BipedEntityModel model, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, int overlay) {
      ((ClientApi)ModuleHost.current("client")).capeRendererSubmit(model, state, matrices, orderedRenderCommandQueue, light, overlay);
   }

   public static boolean weatherAtmosphereHideVanillaClouds() {
      return ((ClientApi)ModuleHost.current("client")).weatherAtmosphereHideVanillaClouds();
   }

   public static boolean cuteSkinCacheApplies(LivingEntityRenderState livingEntityRenderState) {
      return ((ClientApi)ModuleHost.current("client")).cuteSkinCacheApplies(livingEntityRenderState);
   }

   public static Identifier cuteSkinCacheTexture(Identifier id, LivingEntityRenderState livingEntityRenderState, EntityModel model) {
      return ((ClientApi)ModuleHost.current("client")).cuteSkinCacheTexture(id, livingEntityRenderState, model);
   }

   public static void cuteSkinCacheClear() {
      ((ClientApi)ModuleHost.current("client")).cuteSkinCacheClear();
   }

   public static boolean swordHudUpdate(ItemRenderState itemRenderState, ItemStack stack, ItemDisplayContext itemDisplayContext, HeldItemContext heldItemContext) {
      return ((ClientApi)ModuleHost.current("client")).swordHudUpdate(itemRenderState, stack, itemDisplayContext, heldItemContext);
   }

   public static void nameTagsBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).nameTagsBeginFrame(camera, matrix, otherMatrix);
   }

   public static void worldProjectionBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).worldProjectionBeginFrame(camera, matrix, otherMatrix);
   }

   public static void weatherSurfaceRenderAfterLevel() {
      ((ClientApi)ModuleHost.current("client")).weatherSurfaceRenderAfterLevel();
   }

   public static void weatherParticlesRenderAfterLevel() {
      ((ClientApi)ModuleHost.current("client")).weatherParticlesRenderAfterLevel();
   }

   public static void weatherAtmosphereCapture(Matrix4f matrix, Matrix4f otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).weatherAtmosphereCapture(matrix, otherMatrix);
   }

   public static void weatherSurfaceCapture(Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).weatherSurfaceCapture(matrix, otherMatrix);
   }

   public static void weatherParticlesCapture(Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).weatherParticlesCapture(matrix, otherMatrix);
   }

   public static void weatherAtmosphereAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).weatherAtmosphereAddPass(frameGraphBuilder, framebufferSet, gpuBufferSlice);
   }

   public static void weatherSurfaceAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).weatherSurfaceAddPass(frameGraphBuilder, framebufferSet, gpuBufferSlice);
   }

   public static void weatherParticlesAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet framebufferSet, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).weatherParticlesAddPass(frameGraphBuilder, framebufferSet, gpuBufferSlice);
   }


   public static void blockOutlineRendererAfterBreak(BlockPos pos, boolean returnValueZ) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererAfterBreak(pos, returnValueZ);
   }

   public static void blockOutlineRendererAfterUse(BlockHitResult blockHitResult, ActionResult returnValue) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererAfterUse(blockHitResult, returnValue);
   }

   public static void blockOutlineRendererBeforeBreak(BlockPos pos) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererBeforeBreak(pos);
   }

   public static void blockOutlineRendererBeforeUse(BlockHitResult blockHitResult) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererBeforeUse(blockHitResult);
   }

   public static void blockOutlineRendererBeginFrame(Matrix4fc projectionMatrix) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererBeginFrame(projectionMatrix);
   }

   public static void blockOutlineRendererExtract(OutlineRenderState outlineRenderState) {
      ((ClientApi)ModuleHost.current("client")).blockOutlineRendererExtract(outlineRenderState);
   }

   public static boolean blockOutlineRendererRender(boolean translucent, Vec3d pos) {
      return ((ClientApi)ModuleHost.current("client")).blockOutlineRendererRender(translucent, pos);
   }

   public static void bokehBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).bokehBeginFrame(camera, matrix, otherMatrix);
   }

   public static void bokehRender() {
      ((ClientApi)ModuleHost.current("client")).bokehRender();
   }

   public static void cyberspaceBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix, GpuBufferSlice gpuBufferSlice) {
      ((ClientApi)ModuleHost.current("client")).cyberspaceBeginFrame(camera, matrix, otherMatrix, gpuBufferSlice);
   }

   public static boolean cyberspaceHidesClouds() {
      return ((ClientApi)ModuleHost.current("client")).cyberspaceHidesClouds();
   }

   public static void cyberspaceRender() {
      ((ClientApi)ModuleHost.current("client")).cyberspaceRender();
   }

   public static void cyberspaceSky(SkyRenderState skyRenderState) {
      ((ClientApi)ModuleHost.current("client")).cyberspaceSky(skyRenderState);
   }

   public static boolean fireSpriteRecolorActive() {
      return ((ClientApi)ModuleHost.current("client")).fireSpriteRecolorActive();
   }

   public static void lowFireRendererRender(boolean render) {
      ((ClientApi)ModuleHost.current("client")).lowFireRendererRender(render);
   }

   public static boolean lowFireRendererRenderEntityFlame(Entry entry, VertexConsumerProvider vertexConsumerProvider, EntityRenderState entityRenderState, Quaternionf quaternionf) {
      return ((ClientApi)ModuleHost.current("client")).lowFireRendererRenderEntityFlame(entry, vertexConsumerProvider, entityRenderState, quaternionf);
   }

   public static boolean lowFireRendererReplacesOverlay() {
      return ((ClientApi)ModuleHost.current("client")).lowFireRendererReplacesOverlay();
   }

   public static float lowFireRendererVanillaDrop() {
      return ((ClientApi)ModuleHost.current("client")).lowFireRendererVanillaDrop();
   }

   public static void mistStateBeginFrame(Camera camera, Matrix4fc matrix, Matrix4fc otherMatrix) {
      ((ClientApi)ModuleHost.current("client")).mistStateBeginFrame(camera, matrix, otherMatrix);
   }

   public static void mistStateRender() {
      ((ClientApi)ModuleHost.current("client")).mistStateRender();
   }
}
