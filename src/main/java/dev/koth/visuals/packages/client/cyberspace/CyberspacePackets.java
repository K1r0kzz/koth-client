package dev.koth.visuals.packages.client.cyberspace;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos.Mutable;

final class CyberspacePackets {
   static final int MAX_PACKETS = 64;
   static final int MAX_BITS = 60;
   private static final int PACKETS = 50;
   private static final int BITS = 46;
   private static final double NEAR = 3.0;
   private static final double FAR = 28.0;
   private static final double GONE = 50.0;
   private static final float TRAIL_TIME = 0.55F;
   private static final float TRAIL_MAX = 11.0F;
   static final List<CyberspacePackets.Streak> packets = new ArrayList<>();
   static final List<CyberspacePackets.Debris> bits = new ArrayList<>();
   private static float packetDebt;
   private static float bitDebt;
   private static final Mutable probe = new Mutable();

   private CyberspacePackets() {
   }

   static void clear() {
      packets.clear();
      bits.clear();
   }

   static void update(ClientWorld world, double centerX, double centerY, double centerZ, float baseAngle, float deltaTime, boolean spawning) {
      for (int packetIndex = packets.size() - 1; packetIndex >= 0; packetIndex--) {
         CyberspacePackets.Streak streak = packets.get(packetIndex);
         if (!fly(world, streak, deltaTime) || distanceSq(streak.x, streak.y, streak.z, centerX, centerY, centerZ) > 2500.0) {
            packets.remove(packetIndex);
         }
      }

      for (int bitIndex = bits.size() - 1; bitIndex >= 0; bitIndex--) {
         CyberspacePackets.Debris bit = bits.get(bitIndex);
         bit.age += deltaTime;
         bit.y = bit.y + bit.rise * deltaTime;
         bit.spin = bit.spin + bit.spinSpeed * deltaTime;
         if (bit.age >= bit.life || distanceSq(bit.x, bit.y, bit.z, centerX, centerY, centerZ) > 2500.0) {
            bits.remove(bitIndex);
         }
      }

      if (!spawning) {
         packetDebt = 0.0F;
         bitDebt = 0.0F;
      } else {
         ThreadLocalRandom current = ThreadLocalRandom.current();
         packetDebt = Math.min(packetDebt + deltaTime * 16.0F, 3.0F);

         while (packetDebt >= 1.0F && packets.size() < 50) {
            packetDebt--;
            spawnPacket(world, centerX, centerY, centerZ, baseAngle, current);
         }

         bitDebt = Math.min(bitDebt + deltaTime * 18.0F, 3.0F);

         while (bitDebt >= 1.0F && bits.size() < 46) {
            bitDebt--;
            spawnBit(world, centerX, centerY, centerZ, current);
         }
      }
   }

   static void burst(ClientWorld world, double x, double y, double z) {
      ThreadLocalRandom current = ThreadLocalRandom.current();
      int originX = (int)Math.floor(x);
      int originY = (int)Math.floor(y);
      int originZ = (int)Math.floor(z);
      int[][] directions = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};

      for (int[] direction : directions) {
         for (int i = 0; i < 2 && packets.size() < 64; i++) {
            int offsetX = direction[0] == 0 ? current.nextInt(-2, 3) : 0;
            int offsetZ = direction[2] == 0 ? current.nextInt(-2, 3) : 0;
            int offsetY = direction[1] == 0 ? current.nextInt(0, 3) : 0;
            int blockX = originX + offsetX + direction[0];
            int blockY = originY + offsetY + direction[1];
            int blockZ = originZ + offsetZ + direction[2];
            if (open(world, blockX, blockY, blockZ)) {
               CyberspacePackets.Streak streak = packet(blockX + 0.5, blockY + 0.5, blockZ + 0.5, direction[0], direction[1], direction[2], current);
               streak.speed = 20.0F + current.nextFloat() * 8.0F;
               streak.reach = 18.0 + current.nextDouble() * 24.0;
               packets.add(streak);
            }
         }
      }
   }

   private static void spawnPacket(ClientWorld world, double centerX, double centerY, double centerZ, float baseAngle, ThreadLocalRandom current) {
      for (int i = 0; i < 4; i++) {
         double angle = current.nextInt(4) != 0 ? baseAngle + (current.nextDouble() - 0.5) * 2.2 : current.nextDouble() * Math.PI * 2.0;
         double radius = 3.0 + 25.0 * Math.sqrt(current.nextDouble());
         int x = (int)Math.floor(centerX + Math.cos(angle) * radius);
         int z = (int)Math.floor(centerZ + Math.sin(angle) * radius);
         int groundY = groundBelow(world, x, (int)Math.floor(centerY) + 10, z, 28);
         int spawnY = groundY == Integer.MIN_VALUE ? (int)Math.floor(centerY) : groundY + 1;
         if (groundY != Integer.MIN_VALUE && current.nextInt(8) == 0 && open(world, x, spawnY + 1, z)) {
            CyberspacePackets.Streak streak = packet(x + 0.5, spawnY + 0.5, z + 0.5, 0, 1, 0, current);
            streak.speed = 26.0F + current.nextFloat() * 14.0F;
            streak.reach = 60.0 + current.nextDouble() * 40.0;
            streak.size *= 1.25F;
            packets.add(streak);
            return;
         }

         int[] heightOffsets = new int[]{0, 0, 1, 1, 2, 3, 5, 8};
         int y = spawnY + heightOffsets[current.nextInt(heightOffsets.length)];
         if (open(world, x, y, z)) {
            int dirX = 0;
            int dirY = 0;
            int dirZ = 0;
            int roll = current.nextInt(10);
            if (roll < 4) {
               dirX = current.nextBoolean() ? 1 : -1;
            } else if (roll < 8) {
               dirZ = current.nextBoolean() ? 1 : -1;
            } else {
               dirY = roll == 8 ? 1 : -1;
            }

            if (open(world, x + dirX, y + dirY, z + dirZ)) {
               packets.add(packet(x + 0.5, y + 0.5, z + 0.5, dirX, dirY, dirZ, current));
               return;
            }
         }
      }
   }

   private static CyberspacePackets.Streak packet(double x, double y, double z, int dx, int dy, int dz, ThreadLocalRandom current) {
      CyberspacePackets.Streak streak = new CyberspacePackets.Streak();
      streak.x = x;
      streak.y = y;
      streak.z = z;
      streak.dx = dx;
      streak.dy = dy;
      streak.dz = dz;
      streak.speed = 6.0F + current.nextFloat() * 10.0F;
      streak.reach = 14.0 + current.nextDouble() * 40.0;
      streak.size = 0.08F + current.nextFloat() * 0.05F;
      streak.tint = current.nextInt(7) == 0 ? 1.0F : 0.0F;
      streak.turns[0] = x;
      streak.turns[1] = y;
      streak.turns[2] = z;
      streak.turnCount = 1;
      return streak;
   }

   private static boolean fly(ClientWorld world, CyberspacePackets.Streak streak, float deltaTime) {
      streak.age += deltaTime;
      float maxTrail = Math.min(streak.speed * 0.55F, 11.0F);
      if (streak.stopped >= 0.0F) {
         streak.stopped += deltaTime;
         streak.trail = Math.max(0.0F, streak.trail - streak.speed * deltaTime);
         return streak.trail > 0.0F || streak.stopped < 0.15F;
      } else {
         streak.trail = Math.min(maxTrail, streak.trail + streak.speed * deltaTime);
         double remaining = streak.speed * deltaTime;
         ThreadLocalRandom current = ThreadLocalRandom.current();
         int steps = 0;

         while (remaining > 1.0E-6 && steps++ < 16) {
            double coordinate = streak.dx != 0 ? streak.x : (streak.dy != 0 ? streak.y : streak.z);
            int directionSum = streak.dx + streak.dy + streak.dz;
            double boundary = directionSum > 0 ? Math.floor(coordinate - 0.5 + 1.0E-6) + 1.5 : Math.ceil(coordinate - 0.5 - 1.0E-6) - 0.5;
            double toBoundary = Math.abs(boundary - coordinate);
            if (toBoundary > remaining) {
               move(streak, remaining * directionSum);
               streak.reach -= remaining;
               break;
            }

            move(streak, toBoundary * directionSum);
            streak.reach -= toBoundary;
            remaining -= toBoundary;
            if (streak.reach <= 0.0) {
               streak.stopped = 0.0F;
               return true;
            }

            int blockX = (int)Math.floor(streak.x);
            int blockY = (int)Math.floor(streak.y);
            int blockZ = (int)Math.floor(streak.z);
            boolean blocked = !open(world, blockX + streak.dx, blockY + streak.dy, blockZ + streak.dz);
            if ((blocked || current.nextFloat() < 0.14F) && !turn(world, streak, blockX, blockY, blockZ, current) && blocked) {
               streak.stopped = 0.0F;
               return true;
            }
         }

         return true;
      }
   }

   private static void move(CyberspacePackets.Streak streak, double distance) {
      streak.x = streak.x + streak.dx * distance;
      streak.y = streak.y + streak.dy * distance;
      streak.z = streak.z + streak.dz * distance;
   }

   private static boolean turn(ClientWorld world, CyberspacePackets.Streak streak, int x, int y, int z, ThreadLocalRandom current) {
      int[][] candidates = new int[4][];
      int candidateCount = 0;
      int[][] directions = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

      for (int[] direction : directions) {
         boolean perpendicular = direction[0] * streak.dx + direction[1] * streak.dy + direction[2] * streak.dz == 0;
         if (perpendicular && (direction[1] == 0 || current.nextInt(3) == 0) && open(world, x + direction[0], y + direction[1], z + direction[2]) && candidateCount < 4) {
            candidates[candidateCount++] = direction;
         }
      }

      if (candidateCount == 0) {
         return false;
      } else {
         int[] chosen = candidates[current.nextInt(candidateCount)];
         streak.dx = chosen[0];
         streak.dy = chosen[1];
         streak.dz = chosen[2];
         System.arraycopy(streak.turns, 0, streak.turns, 3, 6);
         streak.turns[0] = x + 0.5;
         streak.turns[1] = y + 0.5;
         streak.turns[2] = z + 0.5;
         streak.turnCount = Math.min(streak.turnCount + 1, 3);
         return true;
      }
   }

   private static void spawnBit(ClientWorld world, double centerX, double centerY, double centerZ, ThreadLocalRandom current) {
      for (int i = 0; i < 3; i++) {
         double angle = current.nextDouble() * Math.PI * 2.0;
         double radius = 1.5 + 16.0 * Math.sqrt(current.nextDouble());
         int x = (int)Math.floor(centerX + Math.cos(angle) * radius);
         int z = (int)Math.floor(centerZ + Math.sin(angle) * radius);
         int groundY = groundBelow(world, x, (int)Math.floor(centerY) + 4, z, 14);
         if (groundY != Integer.MIN_VALUE) {
            CyberspacePackets.Debris bit = new CyberspacePackets.Debris();
            bit.x = x + 0.1 + current.nextDouble() * 0.8;
            bit.y = groundY + 1.02 + current.nextDouble() * 0.3;
            bit.z = z + 0.1 + current.nextDouble() * 0.8;
            bit.rise = 0.25F + current.nextFloat() * 0.55F;
            bit.size = 0.035F + current.nextFloat() * 0.045F;
            bit.spin = current.nextFloat() * 6.28F;
            bit.spinSpeed = (current.nextBoolean() ? 1.0F : -1.0F) * (0.8F + current.nextFloat() * 1.6F);
            bit.life = 2.2F + current.nextFloat() * 2.8F;
            bit.tint = current.nextInt(5) == 0 ? 1.0F : 0.0F;
            bits.add(bit);
            return;
         }
      }
   }

   private static int groundBelow(ClientWorld world, int x, int startY, int z, int maxDepth) {
      for (int i = 0; i < maxDepth; i++) {
         int y = startY - i;
         if (!open(world, x, y, z) && open(world, x, y + 1, z)) {
            return y;
         }
      }

      return Integer.MIN_VALUE;
   }

   private static boolean open(ClientWorld world, int x, int y, int z) {
      probe.set(x, y, z);
      if (!world.isPosLoaded(probe)) {
         return false;
      } else {
         BlockState blockState = world.getBlockState(probe);
         return blockState.isAir() || blockState.getCollisionShape(world, probe).isEmpty() && blockState.getFluidState().isEmpty();
      }
   }

   private static double distanceSq(double x, double y, double z, double centerX, double centerY, double centerZ) {
      return (x - centerX) * (x - centerX) + (y - centerY) * (y - centerY) + (z - centerZ) * (z - centerZ);
   }

   static void trail(CyberspacePackets.Streak streak, double[] out) {
      out[0] = streak.x;
      out[1] = streak.y;
      out[2] = streak.z;
      double remaining = streak.trail;
      double curX = streak.x;
      double curY = streak.y;
      double curZ = streak.z;
      int pointCount = 1;

      for (int i = 0; i < streak.turnCount && pointCount < 3 && remaining > 0.0; i++) {
         double turnX = streak.turns[i * 3];
         double turnY = streak.turns[i * 3 + 1];
         double turnZ = streak.turns[i * 3 + 2];
         double segmentLength = Math.sqrt(distanceSq(turnX, turnY, turnZ, curX, curY, curZ));
         if (segmentLength >= remaining) {
            double fraction = remaining / segmentLength;
            curX += (turnX - curX) * fraction;
            curY += (turnY - curY) * fraction;
            curZ += (turnZ - curZ) * fraction;
            remaining = 0.0;
         } else {
            curX = turnX;
            curY = turnY;
            curZ = turnZ;
            remaining -= segmentLength;
         }

         out[pointCount * 3] = curX;
         out[pointCount * 3 + 1] = curY;
         out[pointCount * 3 + 2] = curZ;
         pointCount++;
      }

      for (int fillIndex = pointCount; fillIndex < 3; fillIndex++) {
         out[fillIndex * 3] = out[(pointCount - 1) * 3];
         out[fillIndex * 3 + 1] = out[(pointCount - 1) * 3 + 1];
         out[fillIndex * 3 + 2] = out[(pointCount - 1) * 3 + 2];
      }
   }

   static final class Debris {
      double x;
      double y;
      double z;
      float rise;
      float size;
      float spin;
      float spinSpeed;
      float age;
      float life;
      float tint;
   }

   static final class Streak {
      double x;
      double y;
      double z;
      int dx;
      int dy;
      int dz;
      float speed;
      double reach;
      final double[] turns = new double[9];
      int turnCount;
      float age;
      float stopped = -1.0F;
      float size;
      float tint;
      float trail;
   }
}
