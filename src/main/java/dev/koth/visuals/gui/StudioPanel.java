package dev.koth.visuals.gui;

public interface StudioPanel {
   String title();

   String subtitle();

   String icon();

   default String action() {
      return "Open studio";
   }

   default boolean available() {
      return true;
   }

   default StudioPanel.Corner dock() {
      return StudioPanel.Corner.TOP_LEFT;
   }

   default boolean keepsWorldRunning() {
      return false;
   }

   void setOpen(boolean open);

   void render(UiContext uiContext, float docked, float left);

   boolean mouseDown(float x, float y, int button);

   void mouseDrag(float x, float y);

   void mouseUp(float x, float y, int button);

   boolean scroll(float x, float y, double scrollAmount);

   boolean keyPressed(int key);

   boolean consumeCloseRequest();

   public static enum Corner {
      TOP_LEFT,
      TOP_RIGHT,
      RIGHT;

      public boolean right() {
         return this != TOP_LEFT;
      }
   }
}
