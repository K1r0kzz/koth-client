package dev.koth.combatengine.client.rendering.impl.opengl.utils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ShaderUtil {
   private ShaderUtil() {
   }

   public static String withHeader(String source, String version) {
      String body = source == null ? "" : source;
      return "#version " + (version == null ? "150" : version) + "\n" + body;
   }

   public static boolean hasErrors(String log) {
      return log != null && (log.contains("ERROR") || log.contains("error:"));
   }

   public static List<Integer> errorLines(String log) {
      List<Integer> out = new ArrayList<>();
      if (log == null) {
         return out;
      } else {
         Matcher matcher = Pattern.compile("(\\d+):(\\d+)").matcher(log);

         while (matcher.find()) {
            out.add(Integer.parseInt(matcher.group(2)));
         }

         Collections.sort(out);
         return out;
      }
   }

   public static String summarize(String log, int maxChars) {
      if (log != null && !log.isEmpty()) {
         String firstLine = log.split("\n")[0];
         return firstLine.length() <= maxChars ? firstLine : firstLine.substring(0, maxChars);
      } else {
         return "ok";
      }
   }
}
