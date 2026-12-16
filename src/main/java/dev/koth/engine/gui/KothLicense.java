package dev.koth.engine.gui;

import dev.koth.client.KothClient;
import dev.koth.engine.KothEngine;
import dev.koth.engine.core.DeviceIdentity;
import dev.koth.engine.core.LicenseRuntime;
import dev.koth.engine.render.CardMatrixUtils;
import dev.koth.engine.render.IcoGenUtils;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixClearUtils;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.MatrixPeekUtilsIdentifier;
import dev.koth.engine.render.MatrixStackUtilsAmount;
import dev.koth.engine.render.VertexTextureFont;
import java.awt.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class KothLicense extends Screen implements ScreenGuiApi, GuiClickApi {
   private String licenseContinueText;
   private final StringBuilder stringBuilder;
   private float introFadeAlpha;
   private float layoutScale;
   private volatile boolean secureActivationFlag;
   private boolean kothLicenseActive;
   private float translateAmount;
   private boolean licenseKothFlag;
   private long lastNanoTime;
   private final boolean activationRequired;
   private long lastNanoTimeSecureActivation;
   private final MatrixStackUtilsAmount.Anims field;
   private static final String KOTH_CLIENT = "Koth Client";
   private static final SoundEvent soundEvent = SoundEvent.of(Identifier.of("kothengine", "access_granted"));
   private final ClearEdit xxxxxFocusClearEdit;
   private final long kothLicenseValue;
   private boolean xxxxxKothFlag;
   private final Screen screen;
   private final MatrixStack matrixStack = new MatrixStack();
   private String secureActivationText;
   private long timeMillis;
   private boolean focus;
   private int secureActivationValue;
   private final boolean pressedActive;
   private final boolean resolutionRestoreEnabled;
   private final MatrixStackUtilsAmount.Hits xxxxxFocusHits;
   private volatile boolean activate;
   private static final Identifier identifier = Identifier.of("kothengine", "textures/koth_brand.png");
   private int secureRenderValue;
   private String secureText;

   private void handleScreenResolution(boolean screenResolutionFlag) {
      MinecraftClient instance = MinecraftClient.getInstance();
      if (screenResolutionFlag) {
         instance.setScreen(KothClient.moduleDashboard());
      } else {
         instance.setScreen(this.screen);
      }

      if (!(instance.currentScreen instanceof ScreenGuiApi)) {
         instance.onResolutionChanged();
      }
   }

   protected void init() {
      if (!this.licenseKothFlag) {
         this.licenseKothFlag = true;
         MinecraftClient.getInstance().onResolutionChanged();
      } else {
         super.init();
      }
   }

   private void renderSecureActivation(DrawContext context, float secureActivationValue, float matrixStackValue, long repeatValue) {
      String secureActivationText;
      int secureActivationValue4;
      if (this.activate) {
         secureActivationText = "Contacting license server";
         secureActivationValue4 = -7630437;
      } else if (this.licenseContinueText != null) {
         secureActivationText = this.licenseContinueText;
         secureActivationValue4 = -7630437;
      } else if (this.secureActivationFlag) {
         secureActivationText = LicenseRuntime.getLicenseOwnerLabel();
         secureActivationValue4 = -12922502;
      } else {
         secureActivationText = "Secure Ed25519 activation.";
         secureActivationValue4 = -7630437;
      }

      long nanoTime = System.nanoTime();
      if (this.secureActivationText == null) {
         this.secureActivationText = secureActivationText;
         this.secureActivationValue = secureActivationValue4;
      } else if (!secureActivationText.equals(this.secureActivationText) || secureActivationValue4 != this.secureActivationValue) {
         this.secureText = this.secureActivationText;
         this.secureRenderValue = this.secureActivationValue;
         this.secureActivationText = secureActivationText;
         this.secureActivationValue = secureActivationValue4;
         this.lastNanoTimeSecureActivation = nanoTime;
      }

      float secureActivationLimit = this.lastNanoTimeSecureActivation == 0L
         ? 1.0F
         : MatrixStackUtilsAmount.getAmountForFloat((float)(nanoTime - this.lastNanoTimeSecureActivation) / 1.8E8F);
      if (secureActivationLimit >= 1.0F) {
         this.secureText = null;
      }

      float secureActivationValue5 = MatrixStackUtilsAmount.getAmount(matrixStackValue, 10.0F, 0.82F);
      if (this.secureText != null) {
         this.render(
            context,
            this.secureText,
            this.secureRenderValue,
            secureActivationValue,
            secureActivationValue5 - 3.0F * secureActivationLimit,
            1.0F - secureActivationLimit,
            ""
         );
      }

      this.render(
         context,
         this.secureActivationText,
         this.secureActivationValue,
         secureActivationValue,
         secureActivationValue5 + 3.0F * (1.0F - secureActivationLimit),
         secureActivationLimit,
         this.activate ? getRepeat(repeatValue) : ""
      );
   }

   private static String getRepeat(long repeatValue) {
      int repeatValue2 = (int)(repeatValue / 350L % 4L);
      return ".".repeat(repeatValue2);
   }

   private void renderXxxxxFocus(DrawContext context, int xxxxxFocusValue, int brownValue, int releaseRightBound, int matrixStackLimit, int scaledY) {
      VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
      boolean xxxxxFocusFlag = !this.activate
         && MatrixStackUtilsAmount.canFlag(matrixStackLimit, scaledY, xxxxxFocusValue, brownValue, releaseRightBound, 24.0F);
      float releaseRight = MatrixStackUtilsAmount.getReleaseRight(
         context,
         xxxxxFocusValue,
         brownValue,
         releaseRightBound,
         24.0F,
         IcoGenUtils.getIdentifierGEN_KOTHENGINE_MAP("key"),
         this.field.getAmount("focus", this.focus ? 1.0F : 0.0F, 16.0F),
         this.field.getAmount("field", xxxxxFocusFlag),
         this.field.getAmount("failed", 0.0F, 12.0F)
      );
      int abcdefghijklmnopqrstuvwxyzBrown = fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown(brownValue, 24);
      String formatText = this.formatText(this.stringBuilder.toString(), xxxxxFocusValue + releaseRightBound - 9.0F - releaseRight);
      if (this.stringBuilder.length() == 0) {
         MatrixStackUtilsAmount.handle(
            "KOTH-XXXXX-XXXXX-XXXXX", releaseRight, abcdefghijklmnopqrstuvwxyzBrown, MatrixStackUtilsAmount.getValue(-7630437, 0.55F)
         );
      } else {
         if (this.xxxxxKothFlag) {
            float materialFactor = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() + 2;
            MatrixPeekUtilsRender.renderMatrixPeek(
               context,
               releaseRight - 1.5F,
               brownValue + (24.0F - materialFactor) / 2.0F,
               MatrixStackUtilsAmount.getAmount3(formatText) + 3.0F,
               materialFactor,
               2.0F,
               CardMatrixUtils.getReleaseRight(0.32)
            );
         }

         MatrixStackUtilsAmount.handle(formatText, releaseRight, abcdefghijklmnopqrstuvwxyzBrown, -920587);
      }

      if (this.focus && !this.activate && !this.xxxxxKothFlag) {
         int n4 = (int)fontRenderer.getAbcdefghijklmnopqrstuvwxyzBrown() - 2;
         this.xxxxxFocusClearEdit
            .renderAmountTime(
               context,
               releaseRight + (this.stringBuilder.length() == 0 ? 0.0F : MatrixStackUtilsAmount.getAmount3(formatText) + 1.0F),
               brownValue + (24 - n4) / 2,
               n4,
               MatrixEspUtils.releaseRightValue,
               MatrixClearUtils.getAmount()
            );
      }

      this.xxxxxFocusHits.handle(xxxxxFocusValue, brownValue, releaseRightBound, 24.0F, this::updateXxxxxFocus);
   }

   private void renderTime(DrawContext context, int kothLicenseValue, int matrixStackValue, int kothLicenseDivisor, long kothLicenseValue4) {
      float kothLicenseValue5 = (float)(kothLicenseValue4 - this.timeMillis);
      float nowOffset = kothLicenseValue + 150.0F;
      float y = matrixStackValue + kothLicenseDivisor / 2.0F - 24.0F;
      float kothLicenseLimit = 22.0F * MatrixStackUtilsAmount.getAmount((kothLicenseValue5 - 60.0F) / 340.0F, 1.7F);
      if (kothLicenseLimit > 0.25F) {
         MatrixPeekUtilsRender.renderMatrixPeekForDrawContextFloat(
            context,
            nowOffset - kothLicenseLimit,
            y - kothLicenseLimit,
            kothLicenseLimit * 2.0F,
            kothLicenseLimit * 2.0F,
            kothLicenseLimit,
            MatrixStackUtilsAmount.getValue(-12922502, 0.34F),
            16.0F,
            0.9F
         );
         MatrixPeekUtilsRender.renderMatrixPeek(
            context, nowOffset - kothLicenseLimit, y - kothLicenseLimit, kothLicenseLimit * 2.0F, kothLicenseLimit * 2.0F, kothLicenseLimit, -12922502
         );
         float amountForFloat = MatrixStackUtilsAmount.getAmountForFloat((kothLicenseValue5 - 220.0F) / 200.0F);
         if (amountForFloat > 0.002F) {
            float peekPositionFactor = 24.0F;
            boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(
               context, nowOffset, y, 0.6F + 0.4F * MatrixStackUtilsAmount.getAmount((kothLicenseValue5 - 220.0F) / 300.0F, 2.0F)
            );
            MatrixPeekUtilsIdentifier.handle(
               nowOffset - peekPositionFactor / 2.0F,
               y - peekPositionFactor / 2.0F,
               peekPositionFactor,
               peekPositionFactor,
               IcoGenUtils.getIcoCheck(),
               new Color(MatrixStackUtilsAmount.getValue(-1, amountForFloat), true),
               MatrixPeekUtilsRender.getMatrixStack()
            );
            MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
         }
      }

      float ctxOffset = y + 22.0F + 14.0F;
      this.handlePopTranslate(
         getAmount((kothLicenseValue5 - 360.0F) / 300.0F),
         () -> MatrixStackUtilsAmount.getAmountForDrawContextString(
            context,
            "Access granted",
            MatrixStackUtilsAmount.getAmount(nowOffset - MatrixStackUtilsAmount.getAmount("Access granted", 1.22F) / 2.0F),
            ctxOffset,
            14.0F
         )
      );
      this.handlePopTranslate(
         getAmount((kothLicenseValue5 - 560.0F) / 300.0F), () -> this.handle("Welcome to Koth Client.", nowOffset, ctxOffset + 14.0F + 3.0F, -7630437)
      );
   }

   public boolean shouldPause() {
      return false;
   }

   private void updateLicenseContinue() {
      if (!this.activate && this.timeMillis <= 0L) {
         String trim = this.stringBuilder.toString().trim();
         if (trim.isEmpty()) {
            this.licenseContinueText = "Enter your license key to continue.";
         } else {
            this.licenseContinueText = null;
            this.activate = true;
            Thread thread = new Thread(() -> {
               try {
                  LicenseRuntime.activateLicense(trim);
               } finally {
                  this.activate = false;
                  this.secureActivationFlag = true;
               }
            }, "koth-license-ui");
            thread.setDaemon(true);
            thread.start();
         }
      }
   }

   public boolean keyPressed(KeyInput input) {
      if (this.timeMillis <= 0L && this.lastNanoTime == 0L) {
         int pressedValue = input.key();
         boolean pressedFlag = (input.modifiers() & 10) != 0;
         if (pressedValue == 256) {
            this.updateTimeFlag();
            return true;
         } else if (this.pressedActive) {
            return true;
         } else if (pressedValue == 257 || pressedValue == 335) {
            this.updateLicenseContinue();
            return true;
         } else if (!this.focus) {
            return true;
         } else if (pressedValue == 65 && pressedFlag) {
            this.xxxxxKothFlag = this.stringBuilder.length() > 0;
            return true;
         } else if (pressedValue != 259 && pressedValue != 261) {
            if (pressedValue == 86 && pressedFlag) {
               try {
                  String clipboard = MinecraftClient.getInstance().keyboard.getClipboard();
                  if (clipboard != null) {
                     if (this.xxxxxKothFlag) {
                        this.updateBuilder();
                        this.xxxxxKothFlag = false;
                     }

                     this.handleBuilder(clipboard.trim());
                     this.updateSecureActivation();
                  }
               } catch (Exception var5) {
               }

               return true;
            } else {
               return true;
            }
         } else {
            if (!this.xxxxxKothFlag && !pressedFlag) {
               if (this.stringBuilder.length() > 0) {
                  this.stringBuilder.deleteCharAt(this.stringBuilder.length() - 1);
                  this.updateSecureActivation();
               }
            } else {
               if (this.stringBuilder.length() > 0) {
                  this.updateBuilder();
                  this.updateSecureActivation();
               }

               this.xxxxxKothFlag = false;
            }

            return true;
         }
      } else {
         return true;
      }
   }

   private String formatText(String formatText, float kothLicenseLimit) {
      VertexTextureFont fontRenderer = MatrixStackUtilsAmount.getFontRenderer();
      if (!formatText.isEmpty() && !(fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(formatText) <= kothLicenseLimit)) {
         int start = 0;

         while (start < formatText.length() && fontRenderer.getAbcdefghijklmnopqrstuvwxyzKothfont(formatText.substring(start)) > kothLicenseLimit) {
            start++;
         }

         return formatText.substring(start);
      } else {
         return formatText;
      }
   }

   private void render(
      DrawContext context,
      String kothLicenseText,
      int kothLicenseValue,
      float kothLicenseValue2,
      float priceValue,
      float kothLicenseLimit,
      String kothLicenseText2
   ) {
      if (!(kothLicenseLimit <= 0.002F)) {
         if (kothLicenseValue == -7630437) {
            float scaleValue = MatrixStackUtilsAmount.getAmount(kothLicenseValue2 - MatrixStackUtilsAmount.getAmount(kothLicenseText, 0.82F) / 2.0F);
            MatrixStackUtilsAmount.handlePushScale(
               kothLicenseText + kothLicenseText2, scaleValue, priceValue, 0.82F, MatrixStackUtilsAmount.getValue(kothLicenseValue, kothLicenseLimit)
            );
         } else {
            float kothLicenseValue5 = MatrixStackUtilsAmount.getAmount(kothLicenseValue2 - MatrixStackUtilsAmount.getAmountForString(kothLicenseText) / 2.0F);
            MatrixStackUtilsAmount.getAmount(
               context,
               MatrixStackUtilsAmount.getValue(kothLicenseValue, kothLicenseLimit),
               MatrixStackUtilsAmount.getValue(CardMatrixUtils.getValue(kothLicenseValue, -1, 0.22), kothLicenseLimit),
               kothLicenseText,
               kothLicenseValue5,
               priceValue,
               kothLicenseLimit >= 1.0F
            );
         }
      }
   }

   private void render(
      DrawContext context, int kothLicenseValue, int kothLicenseValue2, boolean kothLicenseFlag, int matrixStackLimit, int scaledY, long repeatValue
   ) {
      int x = kothLicenseValue + 150;
      int xxxxxFocusValue = kothLicenseValue + 18;
      short releaseRightBound = 264;
      this.handlePopTranslate(
         0,
         () -> {
            float y = kothLicenseValue2 + 18 + 14.0F;
            MatrixPeekUtilsRender.renderMatrixPeekForDrawContextFloat(
               context, x - 1.0F, y - 1.0F, 2.0F, 2.0F, 1.0F, CardMatrixUtils.getReleaseRight(0.2 + 0.06 * getAmount(3.6)), 30.0F, 1.0F
            );
            boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(
               context, x, y, 0.82F + 0.18F * MatrixStackUtilsAmount.getAmount((this.translateAmount - 70.0F) / 380.0F, 1.8F)
            );
            MatrixPeekUtilsIdentifier.handle(
               x - 14.0F, kothLicenseValue2 + 18, 28.0F, 28.0F, identifier, new Color(-920587, true), MatrixPeekUtilsRender.getMatrixStack()
            );
            MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
         }
      );
      this.handlePopTranslate(
         1,
         () -> {
            MatrixStackUtilsAmount.getAmountForDrawContextString(
               context,
               "Koth Client",
               MatrixStackUtilsAmount.getAmount(x - MatrixStackUtilsAmount.getAmount("Koth Client", 1.22F) / 2.0F),
               kothLicenseValue2 + 54,
               14.0F
            );
            this.handle(kothLicenseFlag ? "Paste your key to unlock the client." : "License", x, kothLicenseValue2 + 69, -7630437);
         }
      );
      int f2;
      if (kothLicenseFlag) {
         int brownValue = kothLicenseValue2 + 91;
         int kothLicenseValue12 = brownValue + 24 + 6;
         this.handlePopTranslate(2, () -> this.renderXxxxxFocus(context, xxxxxFocusValue, brownValue, releaseRightBound, matrixStackLimit, scaledY));
         this.handlePopTranslate(
            3,
            () -> MatrixStackUtilsAmount.getAmount(
               context,
               this.xxxxxFocusHits,
               this.field,
               "activate",
               this.activate ? "Activating..." : "Activate",
               null,
               xxxxxFocusValue + releaseRightBound,
               kothLicenseValue12,
               24.0F,
               releaseRightBound,
               matrixStackLimit,
               scaledY,
               !this.activate,
               this::updateLicenseContinue
            )
         );
         this.handlePopTranslate(4, () -> this.renderSecureActivation(context, x, kothLicenseValue12 + 24 + 8, repeatValue));
         f2 = kothLicenseValue2 + 175;
      } else {
         String kothLicenseText = LicenseRuntime.getLicenseOwnerLabel();
         this.handlePopTranslate(2, () -> this.render(context, kothLicenseText, true, x, kothLicenseValue2 + 91));
         this.handlePopTranslate(3, () -> this.handle("Verified securely on this device.", x, kothLicenseValue2 + 91 + 22 + 8, -7630437));
         f2 = kothLicenseValue2 + 143;
      }

      int matrixStackValue = f2 + 9;
      this.handlePopTranslate(
         5,
         () -> {
            MatrixPeekUtilsRender.renderMatrixPeek(
               context, xxxxxFocusValue, f2, releaseRightBound, MatrixPeekUtilsRender.getAmount(), CardMatrixUtils.getValueInt()
            );
            String kothLicenseText2 = "Koth Client";
            String kothLicenseText3;
            if (kothLicenseText2 == null) {
               kothLicenseText3 = "...";
            } else if (kothLicenseText2.length() > 10) {
               kothLicenseText3 = kothLicenseText2;
               boolean kothLicenseFlag3 = false;
               byte var9x = 10;
            } else {
               kothLicenseText3 = kothLicenseText2;
            }

            this.handle("Device id", kothLicenseText3, xxxxxFocusValue, matrixStackValue, releaseRightBound);
            this.handle("Version", LicenseRuntime.getClientVersion(), xxxxxFocusValue, matrixStackValue + 14, releaseRightBound);
         }
      );
      this.handlePopTranslate(
         6,
         () -> MatrixStackUtilsAmount.getAmount(
            context,
            this.xxxxxFocusHits,
            this.field,
            "close",
            "Close",
            xxxxxFocusValue + releaseRightBound,
            matrixStackValue + 28 + 10,
            18.0F,
            matrixStackLimit,
            scaledY,
            false,
            this::updateTimeFlag
         )
      );
   }

   public KothLicense(Screen screen, boolean flag, boolean flag2) {
      super(Text.literal("Koth License"));
      this.licenseKothFlag = false;
      this.stringBuilder = new StringBuilder();
      this.focus = true;
      this.xxxxxKothFlag = false;
      this.activate = false;
      this.kothLicenseValue = System.nanoTime();
      this.timeMillis = -1L;
      this.secureActivationFlag = false;
      this.licenseContinueText = null;
      this.xxxxxFocusHits = new MatrixStackUtilsAmount.Hits();
      this.field = new MatrixStackUtilsAmount.Anims();
      this.xxxxxFocusClearEdit = new ClearEdit();
      this.translateAmount = 0.0F;
      this.introFadeAlpha = 1.0F;
      this.layoutScale = 1.0F;
      this.lastNanoTime = 0L;
      this.kothLicenseActive = false;
      this.secureActivationText = null;
      this.secureText = null;
      this.secureActivationValue = 0;
      this.secureRenderValue = 0;
      this.lastNanoTimeSecureActivation = 0L;
      this.screen = screen;
      this.resolutionRestoreEnabled = flag;
      this.activationRequired = flag2;
      this.pressedActive = !flag2;
      DeviceIdentity.ensureDeviceId();
   }

   private void updateSecureActivation() {
      this.secureActivationFlag = false;
      this.licenseContinueText = null;
      this.xxxxxFocusClearEdit.updateTime();
   }

   private void updateBuilder() {
      for (int i = 0; i < this.stringBuilder.length(); i++) {
         this.stringBuilder.setCharAt(i, '\u0000');
      }

      this.stringBuilder.setLength(0);
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      if (this.timeMillis <= 0L && this.lastNanoTime == 0L) {
         if (this.xxxxxFocusHits.canAnimsPress(this.getMin(click.x(), this.width), this.getMin(click.y(), this.height))) {
            return true;
         } else if (this.pressedActive) {
            return true;
         } else {
            this.focus = false;
            this.xxxxxKothFlag = false;
            return true;
         }
      } else {
         return true;
      }
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      MatrixClearUtils.updateTimeAmount();
      MatrixEspUtils.updateFlagTime();
      KothEngine.fontManager.setMatrixStack(this.matrixStack);
      MatrixPeekUtilsRender.handleMatrixStack(this.matrixStack);
      KothRoundedUtils.panelOverlayAmount = 1.0F;
      long timeMillis = System.currentTimeMillis();
      long nanoTime = System.nanoTime();
      if (this.lastNanoTime != 0L && (float)(nanoTime - this.lastNanoTime) / 1000000.0F >= 120.0F) {
         this.handleScreenResolution(this.kothLicenseActive);
      } else {
         if (this.lastNanoTime == 0L && this.timeMillis < 0L && !this.pressedActive && (!this.activationRequired || this.secureActivationFlag)) {
            this.timeMillis = timeMillis;
            this.activate = false;
            this.updateBuilder();
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(soundEvent, 1.0F, 1.0F));
         }

         if (this.timeMillis > 0L && timeMillis - this.timeMillis > 1500L) {
            this.close();
         } else {
            boolean kothLicenseFlag = this.lastNanoTime != 0L;
            this.translateAmount = (float)(nanoTime - this.kothLicenseValue) / 1000000.0F;
            float matrixStackValue = kothLicenseFlag ? (float)(nanoTime - this.lastNanoTime) / 1.2E8F : this.translateAmount / 320.0F;
            float kothLicenseFactor = this.timeMillis > 0L ? 1.0F - getAmount((float)(timeMillis - this.timeMillis - 1200L) / 300.0F) : 1.0F;
            boolean pressedActive2 = !this.pressedActive;
            int kothLicenseDivisor = (pressedActive2 ? 175 : 143) + 79;
            this.layoutScale = Math.min(1.0F, Math.min((this.width - 16) / 300.0F, (float)(this.height - 16) / kothLicenseDivisor));
            int peekValue = (this.width - 300) / 2;
            int kothLicenseValue6 = (this.height - kothLicenseDivisor) / 2;
            boolean kothLicenseFlag3 = !kothLicenseFlag && this.timeMillis <= 0L;
            int matrixStackLimit = kothLicenseFlag3 ? this.getMin(mouseX, this.width) : -4000;
            int scaledY = this.getMin(mouseY, this.height);
            float cardMatrixFactor = this.timeMillis > 0L ? MatrixStackUtilsAmount.getAmountForFloat((float)(timeMillis - this.timeMillis) / 260.0F) : 0.0F;
            this.introFadeAlpha = this.timeMillis > 0L ? 1.0F - MatrixStackUtilsAmount.getMax((float)(timeMillis - this.timeMillis) / 140.0F) : 1.0F;
            MatrixStackUtilsAmount.render(
               context, this.width, this.height, 0.78F * MatrixStackUtilsAmount.getAmountFloat(matrixStackValue, kothLicenseFlag) * kothLicenseFactor
            );
            this.xxxxxFocusHits.update();
            boolean translatePush = MatrixStackUtilsAmount.canTranslatePush(
               context,
               this.width / 2.0F,
               this.height / 2.0F,
               MatrixStackUtilsAmount.getAmount(matrixStackValue, kothLicenseFlag) * (0.97F + 0.03F * kothLicenseFactor) * this.layoutScale
            );
            float panelOverlay = KothRoundedUtils.getPanelOverlay(
               MatrixStackUtilsAmount.getAmountForFloatFlag(matrixStackValue, kothLicenseFlag) * kothLicenseFactor
            );

            try {
               MatrixStackUtilsAmount.render(
                  context,
                  (float)peekValue,
                  (float)kothLicenseValue6,
                  300.0F,
                  (float)kothLicenseDivisor,
                  CardMatrixUtils.getValue(MatrixStackUtilsAmount.getValue(), -16050415, cardMatrixFactor),
                  CardMatrixUtils.getValue(352321535, MatrixStackUtilsAmount.getValue(-12922502, 0.42F), cardMatrixFactor)
               );
               TwoDidUtils.renderMinPeek(context, 2, peekValue, kothLicenseValue6, 300.0F, 97.0F, 10.0F, 0.85F * (1.0F - cardMatrixFactor));
               if (this.introFadeAlpha > 0.002F) {
                  this.render(context, peekValue, kothLicenseValue6, pressedActive2, matrixStackLimit, scaledY, timeMillis);
               }

               if (this.timeMillis > 0L) {
                  this.renderTime(context, peekValue, kothLicenseValue6, kothLicenseDivisor, timeMillis);
               }
            } finally {
               KothRoundedUtils.handlePanelOverlay(panelOverlay);
               MatrixStackUtilsAmount.renderPopMatrices(context, translatePush);
            }

            super.render(context, mouseX, mouseY, deltaTicks);
         }
      }
   }

   private void updateXxxxxFocus() {
      this.focus = true;
      this.xxxxxKothFlag = false;
      this.xxxxxFocusClearEdit.updateTime();
   }

   public KothLicense(Screen screen) {
      this(screen, false);
   }

   private void handlePopTranslate(float translateValue, Runnable runnable) {
      if (!(translateValue <= 0.002F)) {
         MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
         matrixStack.push();
         matrixStack.translate(0.0F, (1.0F - translateValue) * 4.0F, 0.0F);
         float panelOverlay = KothRoundedUtils.getPanelOverlay(translateValue);

         try {
            runnable.run();
         } finally {
            KothRoundedUtils.handlePanelOverlay(panelOverlay);
            matrixStack.pop();
         }
      }
   }

   private void handlePopTranslate(int translateValue, Runnable runnable) {
      float translateFactor = MatrixStackUtilsAmount.getAmountForFloat((this.translateAmount - 70.0F - translateValue * 38.0F) / 230.0F);
      float panelOverlayLimit = translateFactor * this.introFadeAlpha;
      if (!(panelOverlayLimit <= 0.002F)) {
         MatrixStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
         matrixStack.push();
         matrixStack.translate(0.0F, (1.0F - translateFactor) * 4.0F, 0.0F);
         float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);

         try {
            runnable.run();
         } finally {
            KothRoundedUtils.handlePanelOverlay(panelOverlay);
            matrixStack.pop();
         }
      }
   }

   public boolean charTyped(CharInput input) {
      if (this.timeMillis > 0L || this.pressedActive || this.lastNanoTime != 0L) {
         return true;
      } else if (!this.focus) {
         return false;
      } else {
         char codepoint = (char)input.codepoint();
         if (codepoint >= ' ' && codepoint != 127) {
            if (this.xxxxxKothFlag) {
               this.updateBuilder();
               this.xxxxxKothFlag = false;
            }

            if (this.stringBuilder.length() < 128) {
               this.stringBuilder.append(codepoint);
               this.updateSecureActivation();
               return true;
            }
         }

         return false;
      }
   }

   private static float getAmount(float kothLicenseFactor) {
      kothLicenseFactor = MatrixStackUtilsAmount.getMax(kothLicenseFactor);
      return kothLicenseFactor * kothLicenseFactor * (3.0F - 2.0F * kothLicenseFactor);
   }

   private void render(DrawContext context, String kothLicenseText, boolean kothLicenseFlag, float kothLicenseValue, float kothLicenseValue2) {
      int matrixStackValue = kothLicenseFlag ? -12922502 : -1750963;
      float materialFactor = 6.0F;
      float kothLicenseValue5 = 6.0F;
      float kothLicenseValue6 = 10.0F;
      float kothLicenseValue7 = 12.0F;
      float kothLicenseValue8 = kothLicenseValue6
         + materialFactor
         + kothLicenseValue5
         + (float)Math.ceil(MatrixStackUtilsAmount.getAmount3(kothLicenseText))
         + kothLicenseValue7;
      float matrixPeekValue = MatrixStackUtilsAmount.getAmount(kothLicenseValue - kothLicenseValue8 / 2.0F);
      float kothLicenseValue10 = getAmount(kothLicenseFlag ? 2.4 : 3.4);
      MatrixPeekUtilsRender.render(
         context,
         matrixPeekValue,
         kothLicenseValue2,
         kothLicenseValue8,
         22.0F,
         11.0F,
         MatrixStackUtilsAmount.getValue(matrixStackValue, 0.13F),
         MatrixStackUtilsAmount.getValue(matrixStackValue, 0.42F)
      );
      float kothLicenseValue11 = matrixPeekValue + kothLicenseValue6;
      float configsLikeValue = kothLicenseValue2 + (22.0F - materialFactor) / 2.0F + 0.5F;
      MatrixPeekUtilsRender.renderMatrixPeek(
         context,
         kothLicenseValue11,
         configsLikeValue,
         materialFactor,
         materialFactor,
         materialFactor / 2.0F,
         MatrixStackUtilsAmount.getValue(matrixStackValue, 0.3F + 0.34F * kothLicenseValue10),
         3.0F + 2.5F * kothLicenseValue10,
         0.8F
      );
      MatrixPeekUtilsRender.renderMatrixPeek(
         context, kothLicenseValue11, configsLikeValue, materialFactor, materialFactor, materialFactor / 2.0F, matrixStackValue
      );
      MatrixStackUtilsAmount.handle(
         kothLicenseText,
         kothLicenseValue11 + materialFactor + kothLicenseValue5,
         MatrixStackUtilsAmount.getFontRenderer().getAbcdefghijklmnopqrstuvwxyzBrown(Math.round(kothLicenseValue2), 22),
         CardMatrixUtils.getValue(matrixStackValue, -1, 0.3)
      );
   }

   private int getMin(double kothLicenseValue, int kothLicenseValue2) {
      return (int)Math.round(kothLicenseValue2 / 2.0 + (kothLicenseValue - kothLicenseValue2 / 2.0) / this.layoutScale);
   }

   public KothLicense(Screen screen, boolean kothLicenseFlag) {
      this(screen, kothLicenseFlag, false);
   }

   private void updateTimeFlag() {
      if (this.lastNanoTime == 0L) {
         this.lastNanoTime = System.nanoTime();
         this.kothLicenseActive = this.resolutionRestoreEnabled;
      }
   }

   private void handle(String kothLicenseText, String scaleText, int kothLicenseValue, int matrixStackValue, int releaseRightBound) {
      float priceValue = MatrixStackUtilsAmount.getAmount(matrixStackValue, 14.0F, 0.82F);
      MatrixStackUtilsAmount.handlePushScale(kothLicenseText, kothLicenseValue, priceValue, 0.82F, -7630437);
      MatrixStackUtilsAmount.handlePushScale(
         scaleText,
         MatrixStackUtilsAmount.getAmount(kothLicenseValue + releaseRightBound - MatrixStackUtilsAmount.getAmount(scaleText, 0.82F)),
         priceValue,
         0.82F,
         -920587
      );
   }

   private static float getAmount(double kothLicenseDivisor) {
      return (float)((Math.sin(System.nanoTime() / 1.0E9 * Math.PI * 2.0 / kothLicenseDivisor) + 1.0) / 2.0);
   }

   private void handleBuilder(String builderText) {
      for (int i = 0; i < builderText.length() && this.stringBuilder.length() < 128; i++) {
         char charAt = builderText.charAt(i);
         if (charAt >= ' ' && charAt != 127) {
            this.stringBuilder.append(charAt);
         }
      }
   }

   private void handle(String kothLicenseText, float kothLicenseValue, float matrixStackValue, int kothLicenseValue3) {
      MatrixStackUtilsAmount.handlePushScale(
         kothLicenseText,
         MatrixStackUtilsAmount.getAmount(kothLicenseValue - MatrixStackUtilsAmount.getAmount(kothLicenseText, 0.82F) / 2.0F),
         MatrixStackUtilsAmount.getAmount(matrixStackValue, 10.0F, 0.82F),
         0.82F,
         kothLicenseValue3
      );
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
   }

   public void close() {
      this.handleScreenResolution(this.resolutionRestoreEnabled);
   }
}
