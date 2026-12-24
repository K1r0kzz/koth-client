package dev.koth.visuals.module.impl.cosmetics.knives;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.random.RandomGenerator;
import org.joml.Vector3f;

public final class KnifeMoves {
   public final KnifeRig rig;
   public final List<KnifeClip> clips;
   private final Map<String, KnifeClip> byName = new HashMap<>();

   private KnifeMoves(KnifeRig rig, List<KnifeClip> knifeClips) {
      this.rig = rig;
      this.clips = List.copyOf(knifeClips);

      for (KnifeClip knifeClip : knifeClips) {
         this.byName.put(knifeClip.name, knifeClip);
      }
   }

   public static KnifeMoves load(InputStream resourceAsStream, String text) throws IOException {
      return read(new String(resourceAsStream.readAllBytes(), StandardCharsets.UTF_8), text);
   }

   public KnifeClip clip(String text) {
      return this.byName.get(text);
   }

   public List<KnifeClip> of(KnifeClip.ClipKind sort) {
      ArrayList clips = new ArrayList();

      for (KnifeClip clip : this.clips) {
         if (clip.sort == sort) {
            clips.add(clip);
         }
      }

      return clips;
   }

   public KnifeClip pick(KnifeClip.ClipKind sort, boolean allowRare, float rareChance, KnifeClip exclude, RandomGenerator randomGenerator) {
      ArrayList<KnifeClip> common = new ArrayList<>();
      ArrayList<KnifeClip> rare = new ArrayList<>();

      for (KnifeClip clip : this.clips) {
         if (clip.sort == sort) {
            (clip.rare ? rare : common).add(clip);
         }
      }

      ArrayList<KnifeClip> pool = !allowRare || rare.isEmpty() || !common.isEmpty() && !(randomGenerator.nextFloat() < rareChance) ? common : rare;
      if (pool.isEmpty()) {
         return null;
      } else {
         if (pool.size() > 1) {
            pool.remove(exclude);
         }

         float totalWeight = 0.0F;

         for (KnifeClip clip : pool) {
            totalWeight += clip.weight;
         }

         float roll = randomGenerator.nextFloat() * totalWeight;

         for (KnifeClip clip : pool) {
            roll -= clip.weight;
            if (roll <= 0.0F) {
               return clip;
            }
         }

         return pool.getLast();
      }
   }

   public static KnifeMoves read(String text, String readText) {
      KnifeRig knifeRig = new KnifeRig();
      HashMap map = new HashMap();
      ArrayList<KnifeClip> knifeClips = new ArrayList<>();
      KnifeMoves.MoveInfo moveInfo = null;
      String[] lines = text.split("\r?\n");

      for (int i = 0; i < lines.length; i++) {
         String line = lines[i];
         int commentIndex = line.indexOf(35);
         if (commentIndex >= 0) {
            line = line.substring(0, commentIndex);
         }

         line = line.strip();
         if (!line.isEmpty()) {
            String[] tokens = line.split("\\s+");

            try {
               String keyword = tokens[0].toLowerCase(Locale.ROOT);
               if (!Character.isDigit(keyword.charAt(0)) && keyword.charAt(0) != '.' && keyword.charAt(0) != '-') {
                  switch (keyword) {
                     case "fist":
                        knifeRig.fist.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "forearm":
                        knifeRig.yaw = f(tokens, 1);
                        knifeRig.pitch = f(tokens, 2);
                        break;
                     case "twist":
                        knifeRig.twist = f(tokens, 1);
                        break;
                     case "reach":
                        knifeRig.reach = f(tokens, 1);
                        break;
                     case "look":
                        knifeRig.lean = f(tokens, 1);
                        knifeRig.tilt = f(tokens, 2);
                        knifeRig.face = f(tokens, 3);
                        break;
                     case "axes":
                        knifeRig.along.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        knifeRig.flat.set(f(tokens, 4), f(tokens, 5), f(tokens, 6));
                        break;
                     case "hold":
                        knifeRig.hold.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "grip":
                        knifeRig.grip.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "scale":
                        knifeRig.scale = f(tokens, 1);
                        break;
                     case "spin":
                        knifeRig.spinAt.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "tumble":
                        knifeRig.tumbleAt.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "roll":
                        knifeRig.rollAt.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        break;
                     case "spring":
                        knifeRig.springHz = f(tokens, 1);
                        knifeRig.springZeta = f(tokens, 2);
                        break;
                     case "elbow":
                        knifeRig.elbow.set(f(tokens, 1), f(tokens, 2), f(tokens, 3));
                        if (tokens.length > 4) {
                           knifeRig.elbowHz = f(tokens, 4);
                           knifeRig.elbowZeta = f(tokens, 5);
                        }
                        break;
                     case "fly":
                        if (moveInfo == null) {
                           throw new IllegalArgumentException("a toss outside a clip");
                        }

                        moveInfo.fly(tokens);
                        break;
                     case "assembly":
                        String assemblyName = tokens[1];

                        knifeRig.assembly = switch (assemblyName) {
                           case "butterfly" -> KnifeAssembly.butterfly(f(tokens, 2), f(tokens, 3), f(tokens, 4), f(tokens, 5));
                           case "folding" -> KnifeAssembly.folding((int)f(tokens, 2), (int)f(tokens, 3));
                           case "rigid" -> KnifeAssembly.RIGID;
                           default -> throw new IllegalArgumentException("assembly " + tokens[1]);
                        };
                        break;
                     case "rest":
                        for (int restIndex = 1; restIndex + 1 < tokens.length; restIndex += 2) {
                           knifeRig.rest[channel(tokens[restIndex])] = Float.parseFloat(tokens[restIndex + 1]);
                        }
                        break;
                     case "pose":
                        LinkedHashMap readMap = new LinkedHashMap();

                        for (int poseIndex = 2; poseIndex < tokens.length; poseIndex++) {
                           if (tokens[poseIndex].startsWith("@")) {
                              readMap.putAll(known(map, tokens[poseIndex].substring(1)));
                           } else {
                              readMap.put(channel(tokens[poseIndex]), Float.parseFloat(tokens[poseIndex + 1]));
                              poseIndex++;
                           }
                        }

                        map.put(tokens[1], readMap);
                        break;
                     case "clip":
                        if (moveInfo != null) {
                           knifeClips.add(moveInfo.finish(knifeRig));
                        }

                        moveInfo = new KnifeMoves.MoveInfo(tokens);
                        break;
                     case "sound":
                        if (moveInfo == null) {
                           throw new IllegalArgumentException("a sound outside a clip");
                        }

                        moveInfo.sounds.add(new KnifeClip.SoundCue(f(tokens, 1), tokens[2], tokens.length > 3 ? f(tokens, 3) : 1.0F, tokens.length > 4 ? f(tokens, 4) : 1.0F));
                        break;
                     default:
                        throw new IllegalArgumentException("unknown word " + tokens[0]);
                  }
               } else {
                  if (moveInfo == null) {
                     throw new IllegalArgumentException("a key outside a clip");
                  }

                  moveInfo.key(tokens, map);
               }
            } catch (RuntimeException exception) {
               throw new IllegalArgumentException(readText + " line " + (i + 1) + ": " + exception.getMessage() + " (" + lines[i].strip() + ")", exception);
            }
         }
      }

      if (moveInfo != null) {
         knifeClips.add(moveInfo.finish(knifeRig));
      }

      knifeRig.prepare();

      for (KnifeClip knifeClip : knifeClips) {
         knifeClip.bake(knifeRig.springHz, knifeRig.springZeta, knifeRig.rest);
      }

      return new KnifeMoves(knifeRig, knifeClips);
   }

   private static float f(String[] tokens, int index) {
      if (index >= tokens.length) {
         throw new IllegalArgumentException("a number is missing");
      } else {
         return Float.parseFloat(tokens[index]);
      }
   }

   private static int channel(String token) {
      int channelIndex = RigChannel.of(token);
      if (channelIndex < 0) {
         throw new IllegalArgumentException("unknown channel " + token);
      } else {
         return channelIndex;
      }
   }

   private static Map<Integer, Float> known(Map<String, Map<Integer, Float>> poses, String substring) {
      Map map = poses.get(substring);
      if (map == null) {
         throw new IllegalArgumentException("unknown pose " + substring);
      } else {
         return map;
      }
   }

   private static final class MoveInfo {
      final String name;
      final KnifeClip.ClipKind sort;
      final float length;
      boolean rare;
      float weight = 1.0F;
      float strike = -1.0F;
      float springHz = Float.NaN;
      float springZeta = Float.NaN;
      String label = "";
      final List<KnifeClip.SoundCue> sounds = new ArrayList<>();
      final List<KnifeClip.Keyframe> flights = new ArrayList<>();
      final KnifeClip.KeyTracks[] tracks = new KnifeClip.KeyTracks[18];

      MoveInfo(String[] tokens) {
         this.name = tokens[1];
         this.sort = KnifeClip.ClipKind.valueOf(tokens[2].toUpperCase(Locale.ROOT));
         this.length = KnifeMoves.f(tokens, 3);

         for (int index = 4; index < tokens.length; index++) {
            String text = tokens[index];
            switch (text) {
               case "rare":
                  this.rare = true;
                  break;
               case "weight":
                  this.weight = KnifeMoves.f(tokens, ++index);
                  break;
               case "strike":
                  this.strike = KnifeMoves.f(tokens, ++index);
                  break;
               case "spring":
                  this.springHz = KnifeMoves.f(tokens, ++index);
                  this.springZeta = KnifeMoves.f(tokens, ++index);
                  break;
               case "label":
                  this.label = String.join(" ", Arrays.copyOfRange(tokens, index + 1, tokens.length));
                  index = tokens.length;
                  break;
               default:
                  throw new IllegalArgumentException("unknown clip word " + tokens[index]);
            }
         }
      }

      void key(String[] tokens, Map<String, Map<Integer, Float>> poses) {
         float length = Float.parseFloat(tokens[0]);
         if (!(length < 0.0F) && !(length > this.length + 1.0E-4F)) {
            for (int index = 1; index < tokens.length; index++) {
               if (tokens[index].startsWith("@")) {
                  for (var entry : KnifeMoves.known(poses, tokens[index].substring(1)).entrySet()) {
                     this.track(entry.getKey()).put(length, entry.getValue());
                  }
               } else {
                  if (index + 1 >= tokens.length) {
                     throw new IllegalArgumentException("channel " + tokens[index] + " has no value");
                  }

                  this.track(KnifeMoves.channel(tokens[index])).put(length, Float.parseFloat(tokens[index + 1]));
                  index++;
               }
            }
         } else {
            throw new IllegalArgumentException("a key outside the clip's " + this.length + " s");
         }
      }

      void fly(String[] tokens) {
         float from = KnifeMoves.f(tokens, 1);
         float to = KnifeMoves.f(tokens, 2);
         float height = KnifeMoves.f(tokens, 3);
         if (!(from < 0.0F) && !(to > this.length + 1.0E-4F) && !(to - from < 0.05F)) {
            if (height <= 0.0F) {
               throw new IllegalArgumentException("a toss must rise");
            } else {
               for (KnifeClip.Keyframe keyframe : this.flights) {
                  if (from < keyframe.to() && to > keyframe.from()) {
                     throw new IllegalArgumentException("tosses overlap");
                  }
               }

               float tumble = 0.0F;
               float spin = 0.0F;
               float roll = 0.0F;
               Vector3f vector3f = null;

               for (int index = 4; index < tokens.length; index += 2) {
                  if (tokens[index].equals("at")) {
                     vector3f = new Vector3f(KnifeMoves.f(tokens, index + 1), KnifeMoves.f(tokens, index + 2), KnifeMoves.f(tokens, index + 3));
                     index += 2;
                  } else {
                     float turns = KnifeMoves.f(tokens, index + 1);
                     if (turns != Math.round(turns)) {
                        throw new IllegalArgumentException("a toss turns whole turns only");
                     }

                     String text = tokens[index];
                     switch (text) {
                        case "tb":
                           tumble = turns;
                           break;
                        case "sp":
                           spin = turns;
                           break;
                        case "rl":
                           roll = turns;
                           break;
                        default:
                           throw new IllegalArgumentException("a toss turns tb, sp or rl, not " + tokens[index]);
                     }
                  }
               }

               this.flights.add(new KnifeClip.Keyframe(from, to, height, tumble, spin, roll, vector3f));
               this.flights.sort(Comparator.comparingDouble(KnifeClip.Keyframe::from));
            }
         } else {
            throw new IllegalArgumentException("a toss must fly at least 0.05 s within the clip's " + this.length + " s");
         }
      }

      private KnifeClip.KeyTracks track(int channel) {
         if (this.tracks[channel] == null) {
            this.tracks[channel] = new KnifeClip.KeyTracks();
         }

         return this.tracks[channel];
      }

      KnifeClip finish(KnifeRig rig) {
         KnifeClip clip = new KnifeClip(
            this.name, this.sort, this.length, this.rare, this.weight, this.label, this.sounds, this.flights, this.strike, this.springHz, this.springZeta
         );

         for (int channel = 0; channel < 18; channel++) {
            KnifeClip.KeyTracks track = this.tracks[channel];
            if (track != null) {
               if (!track.has(0.0F)) {
                  track.put(0.0F, rig.rest[channel]);
               }

               if (!track.has(this.length)) {
                  float lastValue = track.keys.getLast()[1];
                  track.put(this.length, RigChannel.turn(channel) ? Math.round(lastValue / 360.0F) * 360.0F : rig.rest[channel]);
               }

               int keyCount = track.keys.size();
               clip.times[channel] = new float[keyCount];
               clip.values[channel] = new float[keyCount];

               for (int keyIndex = 0; keyIndex < keyCount; keyIndex++) {
                  clip.times[channel][keyIndex] = track.keys.get(keyIndex)[0];
                  clip.values[channel][keyIndex] = track.keys.get(keyIndex)[1];
               }
            }
         }

         return clip;
      }
   }
}
