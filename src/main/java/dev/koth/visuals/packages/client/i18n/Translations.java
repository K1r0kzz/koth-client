package dev.koth.visuals.packages.client.i18n;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.hud.HudManager;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.setting.Setting;
import dev.koth.visuals.render.Font;
import dev.koth.visuals.render.FontManager;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.Character.UnicodeBlock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.MinecraftClient;
import dev.koth.visuals.annotations.Nullable;

public final class Translations {
   public static final String AUTO = "Auto";
   public static final String ENGLISH = "English";
   public static final String RUSSIAN = "Русский";
   private static final String DICTIONARY = "assets/kothgfx/i18n/ru_ru.json";
   private static final String CYRILLIC = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя№";
   private static final Locale RU = Locale.forLanguageTag("ru");
   private static final Map<String, String> EXACT = new HashMap<>();
   private static final Map<String, String[]> FORMS = new HashMap<>();
   private static final List<Translations.TemplateRule> RULES = new ArrayList<>();
   private static final Map<String, String> BUILT = new LinkedHashMap<String, String>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, String> entry) {
         return this.size() > 1024;
      }

   };
   private static Supplier<String> setting = () -> "Auto";
   @Nullable
   private static String lastSetting;
   @Nullable
   private static String lastGame;
   private static boolean noGame;
   private static volatile Translations.Language current = Translations.Language.ENGLISH;
   private static int revision;
   private static int paused;
   private static boolean loaded;
   private static boolean preloaded;
   @Nullable
   private static final Path MISSING = path("kothgfx.i18n.missing");
   private static final Set<String> missing = ConcurrentHashMap.newKeySet();
   private static int missingWritten;
   private static boolean dumped;

   private Translations() {
   }

   @Nullable
   private static Path path(String text) {
      String property = System.getProperty(text);
      return property != null && !property.isBlank() ? Path.of(property) : null;
   }

   public static void bind(Supplier<String> supplier) {
      setting = Objects.requireNonNull(supplier);
      lastSetting = null;
      lastGame = null;
   }

   public static Translations.Language current() {
      update();
      return current;
   }

   public static boolean russian() {
      return current() == Translations.Language.RUSSIAN;
   }

   public static Locale locale() {
      return russian() ? RU : Locale.ENGLISH;
   }

   public static int revision() {
      update();
      return revision;
   }

   public static void frame() {
      paused = 0;
   }

   public static void pause() {
      paused++;
   }

   public static void resume() {
      if (paused > 0) {
         paused--;
      }
   }

   public static CharSequence display(CharSequence display) {
      if (paused <= 0 && display instanceof String text && !text.isEmpty()) {
         update();
         if (current == Translations.Language.ENGLISH) {
            return display;
         } else {
            String exact = EXACT.get(text);
            return exact != null ? exact : built(text);
         }
      } else {
         return display;
      }
   }

   public static String shown(String title) {
      return display(title).toString();
   }

   public static String tr(String tr) {
      if (tr != null && !tr.isEmpty() && current() != Translations.Language.ENGLISH) {
         String text = EXACT.get(tr);
         return text != null ? text : built(tr);
      } else {
         return tr;
      }
   }

   public static String plural(double count, String singular, String plural) {
      if (current() == Translations.Language.RUSSIAN) {
         String[] forms = FORMS.get(singular + "|" + plural);
         if (forms != null) {
            return russianForm(count, forms);
         }
      }

      return count == 1.0 ? singular : plural;
   }

   private static String built(String text) {
      String built = BUILT.get(text);
      if (built != null) {
         return built;
      } else {
         String otherBuilt = text;
         if (hasLatin(text)) {
            for (Translations.TemplateRule templateRule : RULES) {
               Matcher matcher = templateRule.pattern.matcher(text);
               if (matcher.matches()) {
                  otherBuilt = templateRule.apply(matcher);
                  break;
               }
            }

            if (otherBuilt == text && MISSING != null && !hasCyrillic(text)) {
               missing.add(text);
            }
         }

         BUILT.put(text, otherBuilt);
         return otherBuilt;
      }
   }

   private static boolean hasLatin(String text) {
      for (int i = 0; i < text.length(); i++) {
         char ch = text.charAt(i);
         if (ch >= 'A' && ch <= 'Z' || ch >= 'a' && ch <= 'z') {
            return true;
         }
      }

      return false;
   }

   private static boolean hasCyrillic(String text) {
      for (int i = 0; i < text.length(); i++) {
         if (UnicodeBlock.of(text.charAt(i)) == UnicodeBlock.CYRILLIC) {
            return true;
         }
      }

      return false;
   }

   static String russianForm(double timeValue, String[] forms) {
      if (forms.length < 3) {
         return forms[Math.min(forms.length - 1, timeValue == 1.0 ? 0 : 1)];
      } else {
         double count = Math.abs(timeValue);
         if (count != Math.rint(count)) {
            return forms[1];
         } else {
            long time = (long)count;
            long lastDigit = time % 10L;
            long lastTwo = time % 100L;
            if (lastDigit == 1L && lastTwo != 11L) {
               return forms[0];
            } else {
               return lastDigit < 2L || lastDigit > 4L || lastTwo >= 12L && lastTwo <= 14L ? forms[2] : forms[1];
            }
         }
      }
   }

   private static void update() {
      String text = setting.get();
      String updateLastGame = gameLanguage();
      if (text != lastSetting || updateLastGame != lastGame) {
         lastSetting = text;
         lastGame = updateLastGame;

         Translations.Language language = switch (text) {
            case "English" -> Translations.Language.ENGLISH;
            case "Русский" -> Translations.Language.RUSSIAN;
            default -> updateLastGame != null && updateLastGame.startsWith("ru") ? Translations.Language.RUSSIAN : Translations.Language.ENGLISH;
         };
         if (language == Translations.Language.RUSSIAN) {
            load();
            preload();
         }

         if (language != current) {
            current = language;
            revision++;
            synchronized (BUILT) {
               BUILT.clear();
            }
         }
      }
   }

   @Nullable
   private static String gameLanguage() {
      if (noGame) {
         return null;
      } else {
         try {
            MinecraftClient client = MinecraftClient.getInstance();
            return client != null && client.options != null ? client.options.language : null;
         } catch (LinkageError linkageError) {
            noGame = true;
            return null;
         }
      }
   }

   private static void preload() {
      if (!preloaded && FontManager.REGULAR != null) {
         preloaded = true;

         for (Font font : new Font[]{FontManager.MEDIUM, FontManager.SEMIBOLD, FontManager.REGULAR, FontManager.BOLD}) {
            font.preload("АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя№");
         }
      }
   }

   private static void load() {
      if (!loaded) {
         loaded = true;

         try {
            label84: {
               try (InputStream resourceAsStream = Translations.class.getClassLoader().getResourceAsStream("assets/kothgfx/i18n/ru_ru.json")) {
                  if (resourceAsStream != null) {
                     JsonObject asJsonObject = JsonParser.parseReader(new InputStreamReader(resourceAsStream, StandardCharsets.UTF_8)).getAsJsonObject();

                     for (var entry : asJsonObject.entrySet()) {
                        String stringBuilder = entry.getKey();
                        String text = (entry.getValue()).getAsString();
                        if (!stringBuilder.startsWith("//")) {
                           if (stringBuilder.contains("{")) {
                              RULES.add(Translations.TemplateRule.of(stringBuilder, text));
                           } else if (stringBuilder.contains("|")) {
                              FORMS.put(stringBuilder, text.split("\\|"));
                           } else {
                              EXACT.put(stringBuilder, text);
                           }
                        }
                     }

                     RULES.sort((templateRule, innerTemplateRule) -> Integer.compare(innerTemplateRule.literal, templateRule.literal));
                     KothBase.LOGGER
                        .info("KOTH: loaded {} translations, {} patterns and {} word forms", new Object[]{EXACT.size(), RULES.size(), FORMS.size()});
                     break label84;
                  }

                  KothBase.LOGGER.warn("KOTH: no dictionary at {}", "assets/kothgfx/i18n/ru_ru.json");
               }

               return;
            }
         } catch (Exception exception) {
            KothBase.LOGGER.error("KOTH: could not read {}", "assets/kothgfx/i18n/ru_ru.json", exception);
         }

         if (MISSING != null) {
            Thread thread = new Thread(Translations::writeMissingLoop, "KOTH i18n missing");
            thread.setDaemon(true);
            thread.start();
         }
      }
   }

   private static void writeMissingLoop() {
      while (true) {
         try {
            Thread.sleep(3000L);
            dumpOnce();
            if (missing.size() != missingWritten && MISSING != null) {
               missingWritten = missing.size();
               Files.createDirectories(MISSING.toAbsolutePath().getParent());
               Files.writeString(MISSING, String.join("\n", new TreeSet<>(missing)) + "\n", StandardCharsets.UTF_8);
            }
         } catch (InterruptedException interruptedException) {
            return;
         } catch (Exception entries) {
            KothBase.LOGGER.warn("KOTH: could not write missing translations", entries);
         }
      }
   }

   private static void dumpOnce() throws IOException {
      Path path = path("kothgfx.i18n.dump");
      if (!dumped && path != null && !ModuleManager.all().isEmpty()) {
         dumped = true;
         TreeSet<String> treeSet = new TreeSet<>();

         for (ModuleCategory moduleCategory : ModuleCategory.values()) {
            treeSet.add(moduleCategory.displayName);
            treeSet.add(moduleCategory.tagline);
         }

         ArrayList<Module> thread = new ArrayList<>(ModuleManager.all());
         thread.addAll(HudManager.elements());

         for (Module module : thread) {
            treeSet.add(module.name());
            treeSet.add(module.description());

            for (Setting setting : module.settings()) {
               treeSet.add(setting.name());
               if (setting.description() != null) {
                  treeSet.add(setting.description());
               }

               String sectionBefore = module.sectionBefore(setting);
               if (sectionBefore != null) {
                  treeSet.add(sectionBefore);
               }

               if (setting instanceof ModeSetting modeSetting) {
                  treeSet.addAll(modeSetting.modes());
               }
            }
         }

         treeSet.removeIf(text -> text == null || text.isBlank());
         Files.createDirectories(path.toAbsolutePath().getParent());
         Files.writeString(path, String.join("\n", treeSet) + "\n", StandardCharsets.UTF_8);
         KothBase.LOGGER.info("KOTH: dumped {} module strings to {}", treeSet.size(), path.toAbsolutePath());
      }
   }

   public static enum Language {
      ENGLISH,
      RUSSIAN;
   }

   private record TemplateRule(Pattern pattern, String[] names, String template, int literal) {
      private static final Pattern PLACEHOLDER = Pattern.compile(
         "\\{([nsr][0-9]?)}"
      );
      private static final Pattern OUT = Pattern.compile(
         "\\{([nsr][0-9]?)(?::([^}]*))?}"
      );

      static Translations.TemplateRule of(String text, String otherText) {
         StringBuilder builder = new StringBuilder("^");
         ArrayList<String> texts = new ArrayList<>();
         Matcher matcher = PLACEHOLDER.matcher(text);
         int end = 0;

         int number;
         for (number = 0; matcher.find(); end = matcher.end()) {
            builder.append(Pattern.quote(text.substring(end, matcher.start())));
            number += matcher.start() - end;
            String group = matcher.group(1);
            texts.add(group);
            builder.append(group.charAt(0) == 'n' ? "([-+−]?\\d+(?:[.,]\\d+)?)" : "(.+?)");
         }

         builder.append(Pattern.quote(text.substring(end))).append('$');
         number += text.length() - end;
         return new Translations.TemplateRule(Pattern.compile(builder.toString()), texts.toArray(String[]::new), otherText, number);
      }

      String apply(Matcher matcher) {
         HashMap<String, String> map = new HashMap<>();

         for (int entry = 0; entry < this.names.length; entry++) {
            map.put(this.names[entry], matcher.group(entry + 1));
         }

         Matcher otherMatcher = OUT.matcher(this.template);
         StringBuilder builder = new StringBuilder();

         while (otherMatcher.find()) {
            String text = otherMatcher.group(1);
            String setting = map.getOrDefault(text, "");
            String russianForm;
            if (otherMatcher.group(2) != null) {
               russianForm = Translations.russianForm(number(setting), otherMatcher.group(2).split("\\|"));
            } else if (text.charAt(0) == 's') {
               russianForm = Translations.tr(setting);
            } else {
               russianForm = setting;
            }

            otherMatcher.appendReplacement(builder, Matcher.quoteReplacement(russianForm));
         }

         otherMatcher.appendTail(builder);
         return builder.toString();
      }

      private static double number(String text) {
         try {
            return Double.parseDouble(text.replace(',', '.').replace('−', '-'));
         } catch (NumberFormatException entries) {
            return 0.0;
         }
      }
   }
}
