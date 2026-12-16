package dev.koth.combatengine.client.chunk;

public interface SectionUpdateListener {
   void onSectionAdded(int var1, SectionData var2);

   void onSectionUpdated(int var1, SectionData var2);

   void onSectionRemoved(int var1);

   void onCleared();

   void onPaletteUpdated(int[] var1);
}
