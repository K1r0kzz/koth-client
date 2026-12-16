package dev.koth.engine.utils;

import java.nio.file.Path;
import java.util.List;

public final class KothengineAttribUtils {
   static final String KOTHENGINE = "kothengine";

   public static void handleAttribDiscard(Path path) {
   }

   public static List<String> getPowershellInteractive(long powershellInteractiveValue, String powershellInteractiveText) {
      return List.of();
   }

   private KothengineAttribUtils() {
   }

   public static Path getNext() {
      return null;
   }

   public static void update() {
   }

   public static void handleDiscard(Path path) {
   }

   static String getReplace(String replaceText) {
      return replaceText.replace("'", "''");
   }
}
