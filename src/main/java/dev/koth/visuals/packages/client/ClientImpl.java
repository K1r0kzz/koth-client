package dev.koth.visuals.packages.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.render.state.OutlineRenderState;
import dev.koth.visuals.packages.client.mist.MistState;
import dev.koth.visuals.packages.client.fire.LowFireRenderer;
import dev.koth.visuals.packages.client.fire.FireSpriteRecolor;
import net.minecraft.client.util.math.MatrixStack.Entry;
import dev.koth.visuals.packages.client.cyberspace.Cyberspace;
import dev.koth.visuals.packages.client.bokeh.Bokeh;
import net.minecraft.util.math.BlockPos;
import dev.koth.visuals.packages.client.outline.BlockOutlineRenderer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.ActionResult;
import dev.koth.visuals.packages.client.cape.CapeRenderer;
import dev.koth.visuals.packages.client.sword.SwordHud;
import dev.koth.visuals.packages.client.runtime.WorldProjection;
import net.minecraft.util.Identifier;
import net.minecraft.util.HeldItemContext;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.DefaultFramebufferSet;
import dev.koth.visuals.packages.client.weather.WeatherSurface;
import dev.koth.visuals.packages.client.weather.WeatherParticles;
import dev.koth.visuals.packages.client.weather.WeatherAtmosphere;
import dev.koth.visuals.packages.client.runtime.PerfStats;
import dev.koth.visuals.packages.client.cute.CuteWorld;
import dev.koth.visuals.packages.client.cute.CuteSkinCache;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.player.hand.SwingStyle;
import dev.koth.visuals.loader.api.winter.ClientApi;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.hud.music.lyrics.Lyrics;
import dev.koth.visuals.packages.client.crosshair.Crosshair;
import dev.koth.visuals.packages.client.esp.EspShapes;
import dev.koth.visuals.packages.client.hand.HandMovement;
import dev.koth.visuals.packages.client.i18n.Translations;
import dev.koth.visuals.packages.client.jump.JumpCircles;
import dev.koth.visuals.packages.client.lyrics.sync.LrcParser;
import dev.koth.visuals.packages.client.nametags.NameTags;
import dev.koth.visuals.packages.client.nametags.TagStyle;
import dev.koth.visuals.packages.client.radiance.RadianceRenderer;
import dev.koth.visuals.packages.client.resources.IrisCompat;
import dev.koth.visuals.packages.client.resources.ResourceAccess;
import dev.koth.visuals.packages.client.roles.RolesFont;
import dev.koth.visuals.packages.client.roles.RolesPrefix;
import dev.koth.visuals.packages.client.shockwave.ShockwaveWaves;
import dev.koth.visuals.packages.client.skins.UwuVoice;
import dev.koth.visuals.packages.client.skins.pose.SkinArmPose;
import dev.koth.visuals.packages.client.sound.UiSounds;
import dev.koth.visuals.packages.client.sword.FirstPersonSword;
import dev.koth.visuals.packages.client.sword.SwingController;
import dev.koth.visuals.packages.client.sword.SwordSounds;
import dev.koth.visuals.packages.client.theme.Theme;
import dev.koth.visuals.packages.client.time.WorldTime;
import dev.koth.visuals.packages.client.ui.FrameProfiler;
import dev.koth.visuals.packages.client.ui.text.TextLayout;
import dev.koth.visuals.packages.client.weather.WeatherSounds;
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

public final class ClientImpl implements ClientApi {

   @Override
   public void weatherSoundsStop() {
      WeatherSounds.stop();
   }

   @Override
   public void uwuVoiceStop(MinecraftClient client) {
      UwuVoice.stop(client);
   }

   @Override
   public List textLayoutWrap(Font font, String shown, float size, float maxWidth, float letterSpacing) {
      return TextLayout.wrap(font, shown, size, maxWidth, letterSpacing);
   }

   @Override
   public int themeTint(int color) {
      return Theme.tint(color);
   }

   @Override
   public String textLayoutEllipsize(Font font, String title, float size, float maxWidth, float letterSpacing) {
      return TextLayout.ellipsize(font, title, size, maxWidth, letterSpacing);
   }

   @Override
   public void translationsPause() {
      Translations.pause();
   }

   @Override
   public void translationsResume() {
      Translations.resume();
   }

   @Override
   public void uiSoundsPlay(UiSound uiSound) {
      UiSounds.play(uiSound);
   }

   @Override
   public boolean irisCompatInUse() {
      return IrisCompat.inUse();
   }

   @Override
   public boolean rotationManagerActive() {
      return false;
   }

   @Override
   public int themeGeneration() {
      return Theme.generation();
   }

   @Override
   public boolean livePreviewHidesHud() {
      return false;
   }

   @Override
   public void uiSoundsPlayWith(UiSound uiSound, float pitch, float volume) {
      UiSounds.play(uiSound, pitch, volume);
   }

   @Override
   public int themeAccent() {
      return Theme.accent();
   }

   @Override
   public String translationsTr(String tr) {
      return Translations.tr(tr);
   }

   @Override
   public LivingEntity silentAuraTarget() {
      return null;
   }

   @Override
   public GpuBuffer themeUniforms() {
      return Theme.uniforms();
   }

   @Override
   public Vec3d rotationManagerLook(ClientPlayerEntity player) {
      return player.getRotationVector();
   }

   @Override
   public InputStream resourceAccessOpen(String text) throws java.io.IOException {
      return ResourceAccess.open(text);
   }

   @Override
   public void uiSoundsPlayWith(UiSound uiSound, float pitch) {
      UiSounds.play(uiSound, pitch);
   }

   @Override
   public void crosshairReset() {
      Crosshair.reset();
   }

   @Override
   public float tagStyleLightness(int color) {
      return TagStyle.lightness(color);
   }

   @Override
   public int tagStyleReadable(int color, int background) {
      return TagStyle.readable(color, background);
   }

   @Override
   public boolean livePreviewShowsYou(Module module) {
      return false;
   }

   @Override
   public void rolesFontCamera(Canvas canvas, float x, float y, float size, int color) {
      RolesFont.camera(canvas, x, y, size, color);
   }

   @Override
   public CharSequence translationsDisplay(CharSequence display) {
      return Translations.display(display);
   }

   @Override
   public int themeFollow(int color) {
      return Theme.follow(color);
   }

   @Override
   public float tagStyleClamp01(float progress) {
      return TagStyle.clamp01(progress);
   }

   @Override
   public float espShapesSmoothstep(float lowerEdge, float upperEdge, float x) {
      return EspShapes.smoothstep(lowerEdge, upperEdge, x);
   }

   @Override
   public float espShapesEaseOut(float progress) {
      return EspShapes.easeOut(progress);
   }

   @Override
   public float espShapesGhostRadius(float scale) {
      return EspShapes.ghostRadius(scale);
   }

   @Override
   public float espShapesCircleRadius(float scale) {
      return EspShapes.circleRadius(scale);
   }

   @Override
   public float espShapesCircleHeight(float angle) {
      return EspShapes.circleHeight(angle);
   }

   @Override
   public float espShapesEaseOutBack(float progress) {
      return EspShapes.easeOutBack(progress);
   }

   @Override
   public float espShapesMarkerSize(float scale) {
      return EspShapes.markerSize(scale);
   }

   @Override
   public float espShapesCrystalRadius(float scale) {
      return EspShapes.crystalRadius(scale);
   }

   @Override
   public Vector3f espShapesCrystal(int index, float spin, float radius, float bob, Quaternionf quaternionf, Vector3f vector3f) {
      return EspShapes.crystal(index, spin, radius, bob, quaternionf, vector3f);
   }

   @Override
   public float espShapesOrbitRadius(float scale) {
      return EspShapes.orbitRadius(scale);
   }

   @Override
   public void espShapesOrbitAxes(float lean, float roll, float clock, Vector3f axisU, Vector3f axisV) {
      EspShapes.orbitAxes(lean, roll, clock, axisU, axisV);
   }

   @Override
   public float espShapesSquareSize(float scale) {
      return EspShapes.squareSize(scale);
   }

   @Override
   public float espShapesSquareBreath(float clock) {
      return EspShapes.squareBreath(clock);
   }

   @Override
   public float espShapesSquareCorners(float clock) {
      return EspShapes.squareCorners(clock);
   }

   @Override
   public float espShapesSquareTurn(float clock) {
      return EspShapes.squareTurn(clock);
   }

   @Override
   public float espShapesSquareInnerTurn(float clock) {
      return EspShapes.squareInnerTurn(clock);
   }

   @Override
   public float espShapesSquareInner(float clock) {
      return EspShapes.squareInner(clock);
   }

   @Override
   public float espShapesHelixRadius(float scale) {
      return EspShapes.helixRadius(scale);
   }

   @Override
   public float espShapesFocusMargin(float lock) {
      return EspShapes.focusMargin(lock);
   }

   @Override
   public float espShapesFocusSnap(float age) {
      return EspShapes.focusSnap(age);
   }

   @Override
   public float espShapesFocusBreath(float clock) {
      return EspShapes.focusBreath(clock);
   }

   @Override
   public float espShapesFocusArms(float clock) {
      return EspShapes.focusArms(clock);
   }

   @Override
   public float espShapesPulseReach(float scale) {
      return EspShapes.pulseReach(scale);
   }

   @Override
   public float espShapesPulseAge(int beatIndex, float clock) {
      return EspShapes.pulseAge(beatIndex, clock);
   }

   @Override
   public float espShapesPulseFade(float age) {
      return EspShapes.pulseFade(age);
   }

   @Override
   public float espShapesPulseSpread(float age) {
      return EspShapes.pulseSpread(age);
   }

   @Override
   public float espShapesPulseSwell(float clock) {
      return EspShapes.pulseSwell(clock);
   }

   @Override
   public float espShapesPulseHeart(float scale) {
      return EspShapes.pulseHeart(scale);
   }

   @Override
   public float espShapesSparkleRadius(float scale) {
      return EspShapes.sparkleRadius(scale);
   }

   @Override
   public float espShapesSparkle(int index, float time, float seed, float radius, float rise, Vector3f vector3f) {
      return EspShapes.sparkle(index, time, seed, radius, rise, vector3f);
   }

   @Override
   public void handMovementSetPreview(ItemStack stack) {
      HandMovement.setPreview(stack);
   }

   @Override
   public void handMovementSetDemoSwing(boolean swing) {
      HandMovement.setDemoSwing(swing);
   }

   @Override
   public void handMovementSetDemoWalk(boolean walk) {
      HandMovement.setDemoWalk(walk);
   }

   @Override
   public float[] handMovementShown(Hand hand) {
      return HandMovement.shown(hand);
   }

   @Override
   public boolean handMovementDemoSwing() {
      return HandMovement.demoSwing();
   }

   @Override
   public boolean handMovementDemoWalk() {
      return HandMovement.demoWalk();
   }

   @Override
   public void handMovementHitOnce() {
      HandMovement.hitOnce();
   }

   @Override
   public Hand handMovementLastSwung() {
      return HandMovement.lastSwung();
   }

   @Override
   public boolean handMovementSwingingWithin(Hand hand, float windowSeconds) {
      return HandMovement.swingingWithin(hand, windowSeconds);
   }

   @Override
   public float handMovementSwingSeconds(Hand hand) {
      return HandMovement.swingSeconds(hand);
   }

   @Override
   public double handMovementClock() {
      return HandMovement.clock();
   }

   @Override
   public void handMovementSwingAt(Hand hand, boolean arm, double clock, SwingStyle.SwingTransform scratch) {
      HandMovement.swingAt(hand, arm, clock, scratch);
   }

   @Override
   public float radianceRendererHandLight(float[] palette) {
      return RadianceRenderer.handLight(palette);
   }

   @Override
   public void rolesFontCameraShadow(Canvas canvas, float x, float y, float size, int color) {
      RolesFont.cameraShadow(canvas, x, y, size, color);
   }

   @Override
   public void jumpCirclesClear() {
      JumpCircles.clear();
   }

   @Override
   public boolean handMovementSwingsOwned() {
      return HandMovement.swingsOwned();
   }

   @Override
   public void handMovementArmPose(MatrixStack matrices, Hand hand, int side, float equipProgress) {
      HandMovement.armPose(matrices, hand, side, equipProgress);
   }

   @Override
   public Matrix4f handMovementPlacement(Hand hand, int side, float equipProgress, Matrix4f matrix4f) {
      return HandMovement.placement(hand, side, equipProgress, matrix4f);
   }

   @Override
   public void swingControllerReset() {
      SwingController.reset();
   }

   @Override
   public void swordSoundsPlay(String text, float volume, float pitch) {
      SwordSounds.play(text, volume, pitch);
   }

   @Override
   public boolean swingControllerHeld() {
      return SwingController.held();
   }

   @Override
   public void handMovementFrame() {
      HandMovement.frame();
   }

   @Override
   public void handMovementBeginHands(MatrixStack matrices, float tickDelta, ClientPlayerEntity player) {
      HandMovement.beginHands(matrices, tickDelta, player);
   }

   @Override
   public float handMovementSwayPitch(float pitch) {
      return HandMovement.swayPitch(pitch);
   }

   @Override
   public float handMovementSwayYaw(float yaw) {
      return HandMovement.swayYaw(yaw);
   }

   @Override
   public ItemStack handMovementPreview(Hand hand) {
      return HandMovement.preview(hand);
   }

   @Override
   public float handMovementStudioLowered(ItemStack stack) {
      return HandMovement.studioLowered(stack);
   }

   @Override
   public void handMovementTraceLowered(float seconds) {
      HandMovement.traceLowered(seconds);
   }

   @Override
   public boolean handMovementEmptyHandShown() {
      return HandMovement.emptyHandShown();
   }

   @Override
   public float handMovementEquip(Hand hand, float equipProgress) {
      return HandMovement.equip(hand, equipProgress);
   }

   @Override
   public void handMovementPlace(MatrixStack matrices, Hand hand, int side) {
      HandMovement.place(matrices, hand, side);
   }

   @Override
   public boolean firstPersonSwordRender(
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
   ) {
      return FirstPersonSword.render(player, hand, stack, attack, equip, partialTick, poses, collector, light, dispatcher);
   }

   @Override
   public boolean handMovementSwingItem(MatrixStack matrices, Hand hand, int side) {
      return HandMovement.swingItem(matrices, hand, side);
   }

   @Override
   public boolean handMovementCooldownDip() {
      return HandMovement.cooldownDip();
   }

   @Override
   public boolean handMovementInstantSwitch() {
      return HandMovement.instantSwitch();
   }

   @Override
   public void handMovementOnSwing(Hand hand, int swingTicks) {
      HandMovement.onSwing(hand, swingTicks);
   }

   @Override
   public void swingControllerOnSwing() {
      SwingController.onSwing();
   }

   @Override
   public void jumpCirclesRender() {
      JumpCircles.render();
   }

   @Override
   public void jumpCirclesOnJump(LivingEntity living) {
      JumpCircles.onJump(living);
   }

   @Override
   public void jumpCirclesBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      JumpCircles.beginFrame(camera, viewMatrix, projectionMatrix, gpuBufferSlice);
   }

   @Override
   public void swingControllerOnAttack(PlayerEntity player, Entity entity) {
      SwingController.onAttack(player, entity);
   }

   @Override
   public boolean swingControllerMutes(RegistryEntry registryEntry, double x, double y, double z) {
      return SwingController.mutes(registryEntry, x, y, z);
   }

   @Override
   public void swingControllerAttackStarts() {
      SwingController.attackStarts();
   }

   @Override
   public void swingControllerAttackSwings() {
      SwingController.attackSwings();
   }

   @Override
   public void rolesPrefixDecorate(Entity entity, EntityRenderState entityRenderState) {
      RolesPrefix.decorate(entity, entityRenderState);
   }

   @Override
   public void nameTagsExtract(Entity entity, EntityRenderState entityRenderState) {
      NameTags.extract(entity, entityRenderState);
   }

   @Override
   public void nameTagsRender() {
      NameTags.render();
   }

   @Override
   public boolean nameTagsShowOwn(LivingEntity living) {
      return NameTags.showOwn(living);
   }

   @Override
   public boolean nameTagsCapture(EntityRenderState entityRenderState, MatrixStack matrices) {
      return NameTags.capture(entityRenderState, matrices);
   }

   @Override
   public void livePreviewPose(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState) {
   }

   @Override
   public void radianceRendererExtract(Entity entity, EntityRenderState entityRenderState) {
      RadianceRenderer.extract(entity, entityRenderState);
   }

   @Override
   public OrderedRenderCommandQueue radianceRendererCollector(EntityRenderState returnValue, OrderedRenderCommandQueue root) {
      return RadianceRenderer.collector(returnValue, root);
   }

   @Override
   public OrderedRenderCommandQueue radianceRendererHandCollector(OrderedRenderCommandQueue root) {
      return RadianceRenderer.handCollector(root);
   }

   @Override
   public void radianceRendererDrawHandMask() {
      RadianceRenderer.drawHandMask();
   }

   @Override
   public void radianceRendererHudProjection(int width, int height, float fovDegrees) {
      RadianceRenderer.hudProjection(width, height, fovDegrees);
   }

   @Override
   public void radianceRendererComposite() {
      RadianceRenderer.composite();
   }

   @Override
   public void radianceRendererSubmittingItem(ItemStack stack) {
      RadianceRenderer.submittingItem(stack);
   }

   @Override
   public void radianceRendererBeginFrame(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
      RadianceRenderer.beginFrame(viewMatrix, projectionMatrix);
   }

   @Override
   public void radianceRendererEndLevel() {
      RadianceRenderer.endLevel();
   }

   @Override
   public VertexConsumer radianceRendererMaskBuffer(int packedSlot, RenderLayer renderLayer) {
      return RadianceRenderer.maskBuffer(packedSlot, renderLayer);
   }

   @Override
   public Text rolesPrefixTab(PlayerListEntry playerListEntry, Text label) {
      return RolesPrefix.tab(playerListEntry, label);
   }

   @Override
   public void shockwaveWavesOnLand(Entity entity, double fallDistance) {
      ShockwaveWaves.onLand(entity, fallDistance);
   }

   @Override
   public void shockwaveWavesOnStep(Entity entity) {
      ShockwaveWaves.onStep(entity);
   }

   @Override
   public void shockwaveWavesRender(boolean enabled) {
      ShockwaveWaves.render(enabled);
   }

   @Override
   public void shockwaveWavesBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      ShockwaveWaves.beginFrame(camera, viewMatrix, projectionMatrix, gpuBufferSlice);
   }

   @Override
   public void shockwaveWavesOnBlast(Vec3d vec, float strength) {
      ShockwaveWaves.onBlast(vec, strength);
   }

   @Override
   public void silentAuraTick(MinecraftClient client) {
   }

   @Override
   public void silentAuraAttackTick(MinecraftClient client) {
   }

   @Override
   public void silentAuraEndTick(MinecraftClient client) {
   }

   @Override
   public void auraMarkerRender() {
   }

   @Override
   public void auraMarkerBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
   }

   @Override
   public float rotationManagerSentYaw(float sentYawYaw) {
      return sentYawYaw;
   }

   @Override
   public float rotationManagerSentPitch(float pitch) {
      return pitch;
   }

   @Override
   public void rotationManagerPose(LivingEntity living, LivingEntityRenderState livingEntityRenderState, float partialTick) {
   }

   @Override
   public void rotationManagerServerHasView(ClientPlayerEntity player) {
   }

   @Override
   public Vec2f inputCorrectorMoveVector(PlayerInput playerInput) {
      return null;
   }

   @Override
   public float rotationManagerPacketViewYaw(ClientPlayerEntity player, float yaw) {
      return yaw;
   }

   @Override
   public void rotationManagerServerHasItemView(ClientPlayerEntity player) {
   }

   @Override
   public void velocityMovementBeforeMovement(MinecraftClient client) {
   }

   @Override
   public PlayerInput velocityMovementShapeInput(PlayerInput playerInput) {
      return playerInput;
   }

   @Override
   public void translationsBind(Supplier supplier) {
      Translations.bind(supplier);
   }

   @Override
   public void nameTagsClear() {
      NameTags.clear();
   }

   @Override
   public String tagStyleHearts(float health) {
      return TagStyle.hearts(health);
   }

   @Override
   public boolean rolesFontDrawn(Style style, int color) {
      return RolesFont.drawn(style, color);
   }

   @Override
   public boolean profilePhotoDraw(Canvas canvas, float x, float y, float size, float alpha, int color) {
      return false;
   }

   @Override
   public void translationsFrame() {
      Translations.frame();
   }

   @Override
   public void themeFrame(float deltaSeconds) {
      Theme.frame(deltaSeconds);
   }

   @Override
   public void frameProfilerFrame() {
      FrameProfiler.frame();
   }

   @Override
   public void themeWriteLogo(ByteBuffer buffer, int width) {
      Theme.writeLogo(buffer, width);
   }

   @Override
   public ByteBuffer resourceAccessDirect(String text) throws java.io.IOException {
      return ResourceAccess.direct(text);
   }

   @Override
   public void shockwaveWavesClear() {
      ShockwaveWaves.clear();
   }

   @Override
   public float uwuVoiceSincePlayed() {
      return UwuVoice.sincePlayed();
   }

   @Override
   public Vector3f skinArmPosePalm(PoseFrame poseFrame, int fingerIndex, float fingerLength, Vector3f vector3f) {
      return SkinArmPose.palm(poseFrame, fingerIndex, fingerLength, vector3f);
   }

   @Override
   public void skinArmPoseReach(PoseFrame poseFrame, int fingerIndex, Vector3f vector3f, float length, Vector3f hint, float weight) {
      SkinArmPose.reach(poseFrame, fingerIndex, vector3f, length, hint, weight);
   }

   @Override
   public Vector3f skinArmPoseAngles(Quaternionf quaternionf, Vector3f vector3f) {
      return SkinArmPose.angles(quaternionf, vector3f);
   }

   @Override
   public Lyrics lrcParserParse(String text) {
      return LrcParser.parse(text);
   }

   @Override
   public int worldTimeSelectedTime(String text, int fallbackTicks) {
      return WorldTime.selectedTime(text, fallbackTicks);
   }

   @Override
   public long worldTimeVisualTime(long dayTime, int timeOfDay) {
      return WorldTime.visualTime(dayTime, timeOfDay);
   }

   @Override
   public void rotationManagerSetWorldPass(boolean worldPass) {
   }

   @Override
   public void perfStatsOnClick(int mouseButton) {
      PerfStats.onClick(mouseButton);
   }

   @Override
   public String translationsPlural(double count, String singular, String plural) {
      return Translations.plural(count, singular, plural);
   }

   @Override
   public int cuteWorldNature(int color, String text) {
      return CuteWorld.nature(color, text);
   }

   @Override
   public boolean capeRendererActive() {
      return CapeRenderer.active();
   }

   @Override
   public void capeRendererSubmit(BipedEntityModel bipedEntityModel, PlayerEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, int overlay) {
      CapeRenderer.submit(bipedEntityModel, state, matrices, orderedRenderCommandQueue, light, overlay);
   }

   @Override
   public boolean weatherAtmosphereHideVanillaClouds() {
      return WeatherAtmosphere.hideVanillaClouds();
   }

   @Override
   public boolean cuteSkinCacheApplies(LivingEntityRenderState livingEntityRenderState) {
      return CuteSkinCache.applies(livingEntityRenderState);
   }

   @Override
   public Identifier cuteSkinCacheTexture(Identifier id, LivingEntityRenderState livingEntityRenderState, EntityModel entityModel) {
      return CuteSkinCache.texture(id, livingEntityRenderState, entityModel);
   }

   @Override
   public void cuteSkinCacheClear() {
      CuteSkinCache.clear();
   }

   @Override
   public boolean swordHudUpdate(ItemRenderState itemRenderState, ItemStack stack, ItemDisplayContext itemDisplayContext, HeldItemContext heldItemContext) {
      return SwordHud.update(itemRenderState, stack, itemDisplayContext, heldItemContext);
   }

   @Override
   public void nameTagsBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      NameTags.beginFrame(camera, viewMatrix, projectionMatrix);
   }

   @Override
   public void worldProjectionBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      WorldProjection.beginFrame(camera, viewMatrix, projectionMatrix);
   }

   @Override
   public void weatherSurfaceRenderAfterLevel() {
      WeatherSurface.renderAfterLevel();
   }

   @Override
   public void weatherParticlesRenderAfterLevel() {
      WeatherParticles.renderAfterLevel();
   }

   @Override
   public void weatherAtmosphereCapture(Matrix4f viewMatrix, Matrix4f projectionMatrix) {
      WeatherAtmosphere.capture(viewMatrix, projectionMatrix);
   }

   @Override
   public void weatherSurfaceCapture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      WeatherSurface.capture(viewMatrix, projectionMatrix);
   }

   @Override
   public void weatherParticlesCapture(Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      WeatherParticles.capture(viewMatrix, projectionMatrix);
   }

   @Override
   public void weatherAtmosphereAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice slice) {
      WeatherAtmosphere.addPass(frameGraphBuilder, defaultFramebufferSet, slice);
   }

   @Override
   public void weatherSurfaceAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice slice) {
      WeatherSurface.addPass(frameGraphBuilder, defaultFramebufferSet, slice);
   }

   @Override
   public void weatherParticlesAddPass(FrameGraphBuilder frameGraphBuilder, DefaultFramebufferSet defaultFramebufferSet, GpuBufferSlice shaderFog) {
      WeatherParticles.addPass(frameGraphBuilder, defaultFramebufferSet, shaderFog);
   }


   @Override
   public void blockOutlineRendererAfterBreak(BlockPos pos, boolean success) {
      BlockOutlineRenderer.afterBreak(pos, success);
   }

   @Override
   public void blockOutlineRendererAfterUse(BlockHitResult blockHitResult, ActionResult actionResult) {
      BlockOutlineRenderer.afterUse(blockHitResult, actionResult);
   }

   @Override
   public void blockOutlineRendererBeforeBreak(BlockPos pos) {
      BlockOutlineRenderer.beforeBreak(pos);
   }

   @Override
   public void blockOutlineRendererBeforeUse(BlockHitResult blockHitResult) {
      BlockOutlineRenderer.beforeUse(blockHitResult);
   }

   @Override
   public void blockOutlineRendererBeginFrame(Matrix4fc matrix4fc) {
      BlockOutlineRenderer.beginFrame(matrix4fc);
   }

   @Override
   public void blockOutlineRendererExtract(OutlineRenderState outlineRenderState) {
      BlockOutlineRenderer.extract(outlineRenderState);
   }

   @Override
   public boolean blockOutlineRendererRender(boolean translucent, Vec3d position) {
      return BlockOutlineRenderer.render(translucent, position);
   }

   @Override
   public void bokehBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      Bokeh.beginFrame(camera, viewMatrix, projectionMatrix);
   }

   @Override
   public void bokehRender() {
      Bokeh.render();
   }

   @Override
   public void cyberspaceBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix, GpuBufferSlice gpuBufferSlice) {
      Cyberspace.beginFrame(camera, viewMatrix, projectionMatrix, gpuBufferSlice);
   }

   @Override
   public boolean cyberspaceHidesClouds() {
      return Cyberspace.hidesClouds();
   }

   @Override
   public void cyberspaceRender() {
      Cyberspace.render();
   }

   @Override
   public void cyberspaceSky(SkyRenderState skyRenderState) {
      Cyberspace.sky(skyRenderState);
   }

   @Override
   public boolean fireSpriteRecolorActive() {
      return FireSpriteRecolor.active();
   }

   @Override
   public void lowFireRendererRender(boolean render) {
      LowFireRenderer.render(render);
   }

   @Override
   public boolean lowFireRendererRenderEntityFlame(Entry matrix, VertexConsumerProvider vertexConsumerProvider, EntityRenderState entityRenderState, Quaternionf quaternion) {
      return LowFireRenderer.renderEntityFlame(matrix, vertexConsumerProvider, entityRenderState, quaternion);
   }

   @Override
   public boolean lowFireRendererReplacesOverlay() {
      return LowFireRenderer.replacesOverlay();
   }

   @Override
   public float lowFireRendererVanillaDrop() {
      return LowFireRenderer.vanillaDrop();
   }

   @Override
   public void mistStateBeginFrame(Camera camera, Matrix4fc viewMatrix, Matrix4fc projectionMatrix) {
      MistState.beginFrame(camera, viewMatrix, projectionMatrix);
   }

   @Override
   public void mistStateRender() {
      MistState.render();
   }
}
