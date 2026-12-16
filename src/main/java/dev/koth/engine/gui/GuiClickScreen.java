package dev.koth.engine.gui;

import dev.koth.engine.KothEngine;
import dev.koth.engine.categories.settings.ClientSounds;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.MatrixEspUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

public abstract class GuiClickScreen extends Screen implements ScreenGuiApi, GuiClickApi, ButtonInspectsApi {
   private boolean guiClickActive;
   private boolean guiActive;
   private boolean screenClientActive;
   private DrawContext drawContext;
   private boolean hasInitialized;
   protected final PreviewRail previewRail;
   private final GuiRenderState guiRenderState;
   private final String guiClickText;
   private static boolean contextDrawActive;
   protected final Screen currentScreen;
   private final MatrixStack matrixStack = new MatrixStack();

   protected Screen getJoinFlag() {
      return this.currentScreen;
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      if (!this.screenClientActive && !this.guiActive) {
         this.handleRenderGui(deltaTicks);
         KothEngine.fontManager.setMatrixStack(this.matrixStack);
         MatrixPeekUtilsRender.handleMatrixStack(this.matrixStack);
         KothRoundedUtils.panelOverlayAmount = 1.0F;
         MatrixEspUtils.updateFlagTime();

         label51: {
            try {
               this.previewRail.renderAmountNon(context, this.width, this.height, mouseX, mouseY);
               break label51;
            } catch (Throwable var9) {
               this.updateScreenClient();
            } finally {
               KothRoundedUtils.panelOverlayAmount = 1.0F;
            }

            return;
         }

         if (this.previewRail.isButtonActive()) {
            this.updateScreenClient();
         }
      }
   }

   public boolean keyPressed(KeyInput input) {
      return this.previewRail.canNonFlag(input.key(), input.modifiers()) ? true : super.keyPressed(input);
   }

   protected final void updateRailPreview() {
      this.previewRail.updateFlagAmount();
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      this.previewRail.canButtonMin(click.x(), click.y(), click.button());
      return true;
   }

   public void close() {
      this.previewRail.updateFlagAmount();
   }

   public boolean charTyped(CharInput input) {
      return this.previewRail.isFlag() && this.canMatrixStack(input.codepoint(), input.modifiers()) ? true : super.charTyped(input);
   }

   @Override
   public String formatText() {
      return this.guiClickText;
   }

   public Screen getCurrentScreen() {
      return this.currentScreen;
   }

   protected void updateTimeMax() {
   }

   private int getScaleFactor() {
      Window window = this.client.getWindow();
      return window.calculateScaleFactor((Integer)this.client.options.getGuiScale().getValue(), this.client.forcesUnicodeFont());
   }

   private void handleRenderGui(float guiValue) {
      if (this.isScreenFlag()) {
         this.guiActive = true;

         try {
            if (this.drawContext == null) {
               this.drawContext = new DrawContext(this.client, this.guiRenderState, -10000, -10000);
            }

            this.guiRenderState.clear();
            this.currentScreen.render(this.drawContext, -10000, -10000, guiValue);
         } catch (Throwable var6) {
            this.handleContextDraw(var6);
         } finally {
            this.guiActive = false;
            this.guiRenderState.clear();
            KothRoundedUtils.panelOverlayAmount = 1.0F;
         }
      }
   }

   public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
   }

   private void updateScreenClient() {
      if (!this.screenClientActive) {
         this.screenClientActive = true;

         try {
            this.updateMatrixStack3();
         } finally {
            Screen joinFlag = this.getJoinFlag();
            if (joinFlag == this.currentScreen && this.currentScreen instanceof MatrixMatricesScreen matrixMatricesScreen) {
               matrixMatricesScreen.updateFlag();
            }

            this.client.setScreen(joinFlag);
            handleScaleFactor(this.client);
         }
      }
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      return this.previewRail.canCloseFlag(click.x(), click.y(), click.button(), offsetX, offsetY);
   }

   public void removed() {
      super.removed();
      if (!this.screenClientActive) {
         MinecraftClient client = this.client;
         client.send(() -> handleScaleFactor(client));
      }
   }

   private boolean isScreenFlag() {
      return !contextDrawActive && this.currentScreen instanceof GuiClickApi && this.currentScreen != this;
   }

   public boolean mouseReleased(Click click) {
      this.previewRail.canPreviewClose(click.x(), click.y(), click.button());
      return true;
   }

   protected GuiClickScreen(Screen currentScreen, String guiClickText) {
      super(Text.literal(guiClickText == null ? "" : guiClickText));
      this.guiRenderState = new GuiRenderState();
      this.currentScreen = currentScreen;
      this.guiClickText = guiClickText == null ? "" : guiClickText;
      this.previewRail = new PreviewRail(this);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      return this.previewRail.canMaxAmount(mouseX, mouseY, verticalAmount);
   }

   private static void handleScaleFactor(MinecraftClient client) {
      if (!(client.currentScreen instanceof ScreenGuiApi)) {
         Window window = client.getWindow();
         int calculateScaleFactor = window.calculateScaleFactor((Integer)client.options.getGuiScale().getValue(), client.forcesUnicodeFont());
         if (calculateScaleFactor != window.getScaleFactor()) {
            client.onResolutionChanged();
         }
      }
   }

   public boolean shouldPause() {
      return false;
   }

   protected void updateMatrixStack3() {
   }

   protected void init() {
      if (!this.hasInitialized) {
         this.hasInitialized = true;
         if (this.getScaleFactor() != this.client.getWindow().getScaleFactor()) {
            this.client.onResolutionChanged();
            return;
         }
      }

      this.previewRail.updateMax();
      if (this.isScreenFlag() && (this.currentScreen.width != this.width || this.currentScreen.height != this.height)) {
         try {
            this.currentScreen.resize(this.width, this.height);
         } catch (Throwable var2) {
            this.handleContextDraw(var2);
         }
      }

      if (!this.guiClickActive) {
         this.guiClickActive = true;
         this.previewRail.handleFlagTime(this.isScreenFlag());
         ClientSounds.updateCardOpen();
         this.updateTimeMax();
      }
   }

   private void handleContextDraw(Throwable throwable) {
      contextDrawActive = true;
      this.drawContext = null;
   }
}
