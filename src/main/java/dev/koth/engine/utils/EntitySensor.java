package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Bucketable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.Leashable;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.AbstractChestBoatEntity;
import net.minecraft.entity.vehicle.ChestMinecartEntity;
import net.minecraft.entity.vehicle.StorageMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.Heightmap.Type;

public final class EntitySensor {
   private final Set<UUID> farmLeashedUuidSet = new HashSet<>();
   private final BloodhoundStationaryTracker stationaryVillagers = new BloodhoundStationaryTracker();
   private final BloodhoundStationaryTracker stationaryPearls = new BloodhoundStationaryTracker();
   private final BloodhoundNaturalMarkers naturalMarkers = new BloodhoundNaturalMarkers();
   private final Map<String, Long> hallProofs = new HashMap<>();
   private final Map<String, Long> pearlProofs = new HashMap<>();
   private final Map<String, Long> builtProofs = new HashMap<>();
   private final Map<String, Long> decorProofs = new HashMap<>();
   private int sweepCount;

   public int getSweepCount() {
      return this.sweepCount;
   }

   private void handleLockedTrading(List<EntitySensor.Spot> villagers, ClientWorld world, SiteBook book, long now) {
      ArrayList<EntitySensor.Spot> emitted = new ArrayList<>();
      ArrayList<EntitySensor.Spot> ordered = new ArrayList<>(villagers);
      ordered.sort(Comparator.comparingInt(EntitySensor.Spot::x).thenComparingInt(EntitySensor.Spot::z).thenComparingInt(EntitySensor.Spot::y));

      for (EntitySensor.Spot spot : ordered) {
         if (!canFlag(emitted, spot, 20)) {
            int count = 0;
            int traded = 0;
            int minId = Integer.MAX_VALUE;

            for (EntitySensor.Spot other : villagers) {
               if (Math.abs(other.x - spot.x) <= 10 && Math.abs(other.z - spot.z) <= 10 && Math.abs(other.y - spot.y) <= 4) {
                  count++;
                  minId = Math.min(minId, other.id);
                  if (other.traded) {
                     traded++;
                  }
               }
            }

            BlockPos pos = new BlockPos(spot.x, spot.y, spot.z);
            if (count >= 4 && !this.naturalMarkers.shouldSuppress(world, pos)) {
               int score = traded >= 2 ? Clue.TRADING_HALL_PROOF.clueJoinValue : Clue.TRADING_HALL_PROOF.clueWeight;
               String proofKey = "proof-hall:" + minId;
               book.canTimeJoin(Clue.TRADING_HALL_PROOF, spot.x, spot.y, spot.z, proofKey, score, count + " stationary villagers", now);
               this.hallProofs.put(proofKey, now);
               emitted.add(spot);
            }
         }
      }

      Iterator<Entry<String, Long>> iterator = this.hallProofs.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry<String, Long> proof = iterator.next();
         if (now < proof.getValue() || now - proof.getValue() > 5000L) {
            book.handleTimeFlag(proof.getKey());
            iterator.remove();
         }
      }
   }

   private static boolean isShowArms(ArmorStandEntity armorStandEntity) {
      for (EquipmentSlot equipmentSlot : EquipmentSlot.values()) {
         if (equipmentSlot != EquipmentSlot.BODY && equipmentSlot != EquipmentSlot.SADDLE && !armorStandEntity.getEquippedStack(equipmentSlot).isEmpty()) {
            return true;
         }
      }

      return armorStandEntity.shouldShowArms();
   }

   public void handleFarmLeashed(
      ClientWorld clientWorld, ClientPlayerEntity player, SiteBook siteBook, boolean farmLeashedFlag, boolean farmLeashedFlag2, long farmLeashedValue
   ) {
      this.sweepCount = 0;
      double x = player.getX();
      double z = player.getZ();
      if (player.getVehicle() != null && this.farmLeashedUuidSet.size() < 64) {
         this.farmLeashedUuidSet.add(player.getVehicle().getUuid());
      }

      double farmLeashedValue2 = 36864.0;
      ArrayList arrayList2 = new ArrayList();
      ArrayList<EntitySensor.Spot> lockedVillagers = new ArrayList<>();
      ArrayList<EntitySensor.Spot> stillPearls = new ArrayList<>();
      ArrayList<EntitySensor.Spot> bucketCreatures = new ArrayList<>();
      ArrayList<EntitySensor.Spot> builtCreatures = new ArrayList<>();
      ArrayList<EntitySensor.DecorPoint> decor = new ArrayList<>();
      ArrayList<EntitySensor.Spot> sweepSpots = new ArrayList<>();
      HashMap<Integer, List<Runnable>> pendingEvidence = new HashMap<>();
      HashMap<EntityType<?>, List<EntitySensor.Spot>> hashMap = new HashMap<>();
      int sweepAnimals = 0;
      int sweepItems = 0;

      for (Entity entity : clientWorld.getEntities()) {
         double sweepX = entity.getX() - x;
         double sweepZ = entity.getZ() - z;
         if (entity != player && sweepX * sweepX + sweepZ * sweepZ <= 36864.0 && this.sweepCount < 1024) {
            if (this.isSweepEntity(entity, player, clientWorld, farmLeashedValue)) {
               if (!EntityType.getId(entity.getType()).getPath().equals("item") || sweepItems++ < 64) {
                  this.sweepCount++;
               }

               double ownDy = entity.getY() - player.getY();
               if (sweepSpots.size() < 1024) {
                  sweepSpots.add(
                     new EntitySensor.Spot(
                        entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(), sweepX * sweepX + ownDy * ownDy + sweepZ * sweepZ <= 64.0, entity.getId()
                     )
                  );
               }

               if (EntityType.getId(entity.getType()).getPath().equals("ender_pearl")) {
                  double dy = entity.getY() - player.getY();
                  if (sweepX * sweepX + dy * dy + sweepZ * sweepZ > 64.0
                     && (!farmLeashedFlag2 || canTopMotion(clientWorld, entity.getBlockX(), entity.getBlockY(), entity.getBlockZ()))) {
                     stillPearls.add(new EntitySensor.Spot(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(), false, entity.getId()));
                  }
               }

               if (entity instanceof Bucketable bucketable && bucketable.isFromBucket()) {
                  double dy = entity.getY() - player.getY();
                  if (sweepX * sweepX + dy * dy + sweepZ * sweepZ > 64.0
                     && (!farmLeashedFlag2 || canTopMotion(clientWorld, entity.getBlockX(), entity.getBlockY(), entity.getBlockZ()))) {
                     bucketCreatures.add(new EntitySensor.Spot(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(), false, entity.getId()));
                  }
               }

               String sweepId = EntityType.getId(entity.getType()).getPath();
               int decorKind = decorKind(entity, sweepId);
               if (decorKind >= 0
                  && decor.size() < 512
                  && sweepX * sweepX + ownDy * ownDy + sweepZ * sweepZ > 64.0
                  && (!farmLeashedFlag2 || canTopMotion(clientWorld, entity.getBlockX(), entity.getBlockY(), entity.getBlockZ()))) {
                  decor.add(
                     new EntitySensor.DecorPoint(
                        new EntitySensor.Spot(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(), false, entity.getId()), decorKind
                     )
                  );
               }

               boolean curing = entity instanceof ZombieVillagerEntity zombie && zombie.isConverting();
               boolean built = curing
                  || entity instanceof IronGolemEntity golem && golem.isPlayerCreated()
                  || sweepId.equals("snow_golem")
                  || sweepId.equals("copper_golem")
                  || sweepId.equals("shulker") && clientWorld.getRegistryKey() != World.END;
               double builtDy = entity.getY() - player.getY();
               if (built
                  && sweepX * sweepX + builtDy * builtDy + sweepZ * sweepZ > 64.0
                  && (!farmLeashedFlag2 || canTopMotion(clientWorld, entity.getBlockX(), entity.getBlockY(), entity.getBlockZ()))) {
                  builtCreatures.add(new EntitySensor.Spot(entity.getBlockX(), entity.getBlockY(), entity.getBlockZ(), curing, entity.getId()));
               }
            } else if (entity.isAlive()
               && !entity.isRemoved()
               && entity instanceof AnimalEntity
               && !(entity instanceof TameableEntity)
               && !this.canPassengerHolder(entity, player)
               && !BloodhoundSweepEntityTypes.alwaysExcluded(EntityType.getId(entity.getType()).getPath())
               && sweepAnimals < 256) {
               sweepAnimals++;
            }
         }

         if (entity != player && entity.isAlive() && !(entity instanceof PlayerEntity)) {
            double farmLeashedFactor = entity.getX() - x;
            double farmLeashedFactor2 = entity.getZ() - z;
            if (!(farmLeashedFactor * farmLeashedFactor + farmLeashedFactor2 * farmLeashedFactor2 > farmLeashedValue2)) {
               int blockX = entity.getBlockX();
               int blockY = entity.getBlockY();
               int blockZ = entity.getBlockZ();
               if (!this.canPassengerHolder(entity, player)) {
                  String uuidAsString = entity.getUuidAsString();
                  boolean farmLeashedFlag3 = !farmLeashedFlag2 || canTopMotion(clientWorld, blockX, blockY, blockZ);
                  if (entity instanceof VillagerEntity villagerEntity) {
                     boolean farmLeashedFlag4 = villagerEntity.getVillagerData().level() >= 2;
                     if (farmLeashedFlag3 && canNitwitNone(villagerEntity)) {
                        boolean stationary = this.stationaryVillagers
                           .observe(villagerEntity.getUuid(), villagerEntity.getX(), villagerEntity.getY(), villagerEntity.getZ(), farmLeashedValue);
                        double vertical = villagerEntity.getY() - player.getY();
                        if (stationary
                           && !villagerEntity.isSleeping()
                           && farmLeashedFactor * farmLeashedFactor + vertical * vertical + farmLeashedFactor2 * farmLeashedFactor2 > 64.0) {
                           lockedVillagers.add(new EntitySensor.Spot(blockX, blockY, blockZ, farmLeashedFlag4, entity.getId()));
                        }
                     }

                     if (farmLeashedFlag4) {
                        pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                           .add(() -> siteBook.canFlag(Clue.TRADED_VILLAGER, blockX, blockY, blockZ, "vil:" + uuidAsString, farmLeashedValue));
                     }
                  } else if (entity instanceof IronGolemEntity) {
                     if (farmLeashedFlag3) {
                        arrayList2.add(new EntitySensor.Spot(blockX, blockY, blockZ, false, entity.getId()));
                     }
                  } else if (entity instanceof ItemFrameEntity itemFrameEntity) {
                     if (itemFrameEntity.getHeldItemStack().isEmpty() || farmLeashedFlag && itemFrameEntity.getHeldItemStack().isOf(Items.ELYTRA)) {
                        continue;
                     }

                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(() -> siteBook.canFlag(Clue.ITEM_FRAME, blockX, blockY, blockZ, "frame:" + uuidAsString, farmLeashedValue));
                  } else if (entity instanceof ArmorStandEntity armorStandEntity) {
                     if (armorStandEntity.isMarker()) {
                        continue;
                     }

                     int standStrength = isShowArms(armorStandEntity) ? Clue.ARMOR_STAND.clueWeight : 3;
                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(
                           () -> siteBook.canTimeJoin(Clue.ARMOR_STAND, blockX, blockY, blockZ, "stand:" + uuidAsString, standStrength, null, farmLeashedValue)
                        );
                  } else if (entity instanceof StorageMinecartEntity && !(entity instanceof ChestMinecartEntity) || entity instanceof AbstractChestBoatEntity) {
                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(() -> siteBook.canFlag(Clue.STORAGE_CART, blockX, blockY, blockZ, "cart:" + uuidAsString, farmLeashedValue));
                  }

                  if (entity instanceof TameableEntity tameableEntity && tameableEntity.isTamed()
                     || entity instanceof AbstractHorseEntity abstractHorseEntity && abstractHorseEntity.isTame()) {
                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(() -> siteBook.canFlag(Clue.PET, blockX, blockY, blockZ, "pet:" + uuidAsString, farmLeashedValue));
                  } else if (entity instanceof MobEntity mobEntity && mobEntity.hasCustomName() && !(entity instanceof VillagerEntity)) {
                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(() -> siteBook.canFlag(Clue.NAMED_MOB, blockX, blockY, blockZ, "name:" + uuidAsString, farmLeashedValue));
                  }

                  if (entity instanceof Leashable leashable && leashable.isLeashed()) {
                     pendingEvidence.computeIfAbsent(entity.getId(), ignored -> new ArrayList<>())
                        .add(() -> siteBook.canFlag(Clue.LEASHED, blockX, blockY, blockZ, "leash:" + uuidAsString, farmLeashedValue));
                  }

                  if (entity instanceof AnimalEntity && !(entity instanceof TameableEntity)) {
                     hashMap.computeIfAbsent(entity.getType(), entityType -> new ArrayList<>())
                        .add(new EntitySensor.Spot(blockX, blockY, blockZ, false, entity.getId()));
                  }
               }
            }
         }
      }

      this.sweepCount = Math.min(1024, this.sweepCount + sweepAnimals);
      Set<Integer> ownClusterIds = ownClusterIds(sweepSpots);
      pendingEvidence.forEach((id, actions) -> {
         if (!ownClusterIds.contains(id)) {
            actions.forEach(Runnable::run);
         }
      });
      arrayList2.removeIf(spot -> ownClusterIds.contains(((EntitySensor.Spot)spot).id));
      lockedVillagers.removeIf(spot -> ownClusterIds.contains(spot.id));
      hashMap.values().forEach(spots -> spots.removeIf(spot -> ownClusterIds.contains(spot.id)));
      stillPearls.removeIf(spot -> ownClusterIds.contains(spot.id));
      bucketCreatures.removeIf(spot -> ownClusterIds.contains(spot.id));
      builtCreatures.removeIf(spot -> ownClusterIds.contains(spot.id));
      decor.removeIf(point -> ownClusterIds.contains(point.spot.id));
      this.stationaryVillagers.prune(farmLeashedValue);
      this.stationaryPearls.prune(farmLeashedValue);
      this.handleLockedTrading(lockedVillagers, clientWorld, siteBook, farmLeashedValue);
      this.handlePearlStasis(stillPearls, siteBook, farmLeashedValue);
      handleAquarium(bucketCreatures, siteBook, farmLeashedValue);
      this.handleBuiltCreatures(builtCreatures, siteBook, farmLeashedValue);
      this.handleDecor(decor, siteBook, farmLeashedValue);
      handle(arrayList2, 3, 16, Clue.IRON_FARM, "farm:", siteBook, farmLeashedValue);

      for (Entry entry : hashMap.entrySet()) {
         handle(
            (List<EntitySensor.Spot>)entry.getValue(),
            12,
            10,
            Clue.ANIMAL_PEN,
            "pen:" + EntityType.getId((EntityType)entry.getKey()) + ":",
            siteBook,
            farmLeashedValue
         );
      }
   }

   private static int decorKind(Entity entity, String id) {
      if (id.equals("painting") || id.equals("item_frame") || id.equals("glow_item_frame") || id.equals("armor_stand")) {
         return 0;
      } else if (entity instanceof VillagerEntity) {
         return 1;
      } else if (entity instanceof IronGolemEntity golem) {
         return golem.isPlayerCreated() ? 5 : 4;
      } else if (!(entity instanceof StorageMinecartEntity) && !(entity instanceof AbstractChestBoatEntity)) {
         return !(entity instanceof TameableEntity tame && tame.isTamed())
               && !(entity instanceof AbstractHorseEntity horse && horse.isTame())
               && !(entity instanceof MobEntity mob && mob.hasCustomName())
               && !(entity instanceof Leashable leash && leash.isLeashed())
            ? -1
            : 2;
      } else {
         return 3;
      }
   }

   private void handleDecor(List<EntitySensor.DecorPoint> decor, SiteBook book, long now) {
      ArrayList<EntitySensor.DecorPoint> ordered = new ArrayList<>(decor);
      ordered.sort(Comparator.<EntitySensor.DecorPoint>comparingInt(p -> p.spot.x).thenComparingInt(p -> p.spot.z).thenComparingInt(p -> p.spot.y));
      boolean[] used = new boolean[ordered.size()];

      for (int i = 0; i < ordered.size(); i++) {
         if (!used[i]) {
            ArrayList<EntitySensor.Spot> group = new ArrayList<>();
            ArrayList<EntitySensor.DecorPoint> groupPoints = new ArrayList<>();
            group.add(ordered.get(i).spot);
            groupPoints.add(ordered.get(i));
            used[i] = true;

            for (int at = 0; at < group.size(); at++) {
               EntitySensor.Spot current = group.get(at);

               for (int j = 0; j < ordered.size(); j++) {
                  EntitySensor.Spot other = ordered.get(j).spot;
                  if (!used[j] && Math.abs(current.x - other.x) <= 12 && Math.abs(current.y - other.y) <= 12 && Math.abs(current.z - other.z) <= 12) {
                     used[j] = true;
                     group.add(other);
                     groupPoints.add(ordered.get(j));
                  }
               }
            }

            int[] counts = new int[6];
            ArrayList<EntitySensor.Spot> decorations = new ArrayList<>();

            for (EntitySensor.DecorPoint point : groupPoints) {
               counts[point.kind]++;
               if (point.kind == 0) {
                  decorations.add(point.spot);
               }
            }

            int roomStrength = BloodhoundDecorScoring.roomStrength(counts);
            if (roomStrength != 0 || !decorations.isEmpty()) {
               boolean useDecorOnly = !decorations.isEmpty() && (roomStrength == 0 || decorations.size() >= 3);
               EntitySensor.Spot center = evidenceCenter(useDecorOnly ? decorations : group);
               Clue clue = roomStrength > 0 ? Clue.DECORATED_ROOM : Clue.DECOR;
               int strength = roomStrength > 0 ? roomStrength : (decorations.size() >= 2 ? 6 : 4);
               String key = "decor:" + center.id;
               book.canTimeJoin(clue, center.x, center.y, center.z, key, strength, group.size() + " grouped entities", now);
               if (clue == Clue.DECORATED_ROOM) {
                  this.decorProofs.put(key, now);
               } else {
                  this.decorProofs.remove(key);
               }
            }
         }
      }

      Iterator<Entry<String, Long>> iterator = this.decorProofs.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry<String, Long> proof = iterator.next();
         if (now < proof.getValue() || now - proof.getValue() > 5000L) {
            book.handleTimeFlag(proof.getKey());
            iterator.remove();
         }
      }
   }

   static Set<Integer> ownClusterIds(List<EntitySensor.Spot> spots) {
      boolean[] flagged = new boolean[spots.size()];
      ArrayDeque<Integer> queue = new ArrayDeque<>();

      for (int i = 0; i < spots.size(); i++) {
         if (spots.get(i).traded) {
            flagged[i] = true;
            queue.add(i);
         }
      }

      while (!queue.isEmpty()) {
         EntitySensor.Spot current = spots.get(queue.removeFirst());

         for (int j = 0; j < spots.size(); j++) {
            EntitySensor.Spot other = spots.get(j);
            if (!flagged[j]
               && Math.abs((long)current.x - other.x) <= 24L
               && Math.abs((long)current.y - other.y) <= 24L
               && Math.abs((long)current.z - other.z) <= 24L) {
               flagged[j] = true;
               queue.add(j);
            }
         }
      }

      Set<Integer> ids = new HashSet<>();

      for (int ix = 0; ix < spots.size(); ix++) {
         if (flagged[ix]) {
            ids.add(spots.get(ix).id);
         }
      }

      return ids;
   }

   private void handleBuiltCreatures(List<EntitySensor.Spot> creatures, SiteBook book, long now) {
      ArrayList<EntitySensor.Spot> ordered = new ArrayList<>(creatures);
      ordered.sort(Comparator.comparingInt(EntitySensor.Spot::x).thenComparingInt(EntitySensor.Spot::z).thenComparingInt(EntitySensor.Spot::y));
      boolean[] used = new boolean[ordered.size()];

      for (int i = 0; i < ordered.size(); i++) {
         EntitySensor.Spot spot = ordered.get(i);
         Clue clue = spot.traded ? Clue.VILLAGER_CURING : Clue.PLAYER_MADE_CREATURE;
         book.canFlag(clue, spot.x, spot.y, spot.z, "built:" + spot.id, now);
         if (!used[i]) {
            ArrayList<EntitySensor.Spot> group = new ArrayList<>();
            group.add(spot);
            used[i] = true;

            for (int at = 0; at < group.size(); at++) {
               EntitySensor.Spot current = group.get(at);

               for (int j = 0; j < ordered.size(); j++) {
                  EntitySensor.Spot other = ordered.get(j);
                  if (!used[j] && Math.abs(current.x - other.x) <= 16 && Math.abs(current.y - other.y) <= 16 && Math.abs(current.z - other.z) <= 16) {
                     used[j] = true;
                     group.add(other);
                  }
               }
            }

            if (group.size() >= 2) {
               EntitySensor.Spot center = evidenceCenter(group);
               String key = "built-group:" + center.id;
               book.canTimeJoin(Clue.PLAYER_MADE_GROUP, center.x, center.y, center.z, key, 56, group.size() + " player made creatures", now);
               this.builtProofs.put(key, now);
            }
         }
      }

      Iterator<Entry<String, Long>> iterator = this.builtProofs.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry<String, Long> proof = iterator.next();
         if (now < proof.getValue() || now - proof.getValue() > 5000L) {
            book.handleTimeFlag(proof.getKey());
            iterator.remove();
         }
      }
   }

   private static void handleAquarium(List<EntitySensor.Spot> creatures, SiteBook book, long now) {
      ArrayList<EntitySensor.Spot> ordered = new ArrayList<>(creatures);
      ordered.sort(Comparator.comparingInt(EntitySensor.Spot::x).thenComparingInt(EntitySensor.Spot::z).thenComparingInt(EntitySensor.Spot::y));
      boolean[] used = new boolean[ordered.size()];

      for (int i = 0; i < ordered.size(); i++) {
         if (!used[i]) {
            EntitySensor.Spot origin = ordered.get(i);
            ArrayList<EntitySensor.Spot> group = new ArrayList<>();
            group.add(origin);
            used[i] = true;

            for (int at = 0; at < group.size(); at++) {
               EntitySensor.Spot current = group.get(at);

               for (int j = 0; j < ordered.size(); j++) {
                  EntitySensor.Spot other = ordered.get(j);
                  if (!used[j] && Math.abs(current.x - other.x) <= 10 && Math.abs(current.y - other.y) <= 10 && Math.abs(current.z - other.z) <= 10) {
                     used[j] = true;
                     group.add(other);
                  }
               }
            }

            int strength = group.size() >= 4 ? Clue.AQUARIUM.clueJoinValue : Clue.AQUARIUM.clueWeight;
            EntitySensor.Spot center = evidenceCenter(group);
            book.canTimeJoin(
               Clue.AQUARIUM,
               center.x,
               center.y,
               center.z,
               "aquarium:" + center.id,
               strength,
               group.size() == 1 ? "creature from a bucket" : group.size() + " creatures from buckets",
               now
            );
         }
      }
   }

   private void handlePearlStasis(List<EntitySensor.Spot> pearls, SiteBook book, long now) {
      ArrayList<EntitySensor.Spot> ordered = new ArrayList<>(pearls);
      ordered.sort(Comparator.comparingInt(EntitySensor.Spot::x).thenComparingInt(EntitySensor.Spot::z).thenComparingInt(EntitySensor.Spot::y));
      boolean[] used = new boolean[ordered.size()];

      for (int i = 0; i < ordered.size(); i++) {
         if (!used[i]) {
            EntitySensor.Spot origin = ordered.get(i);
            ArrayList<EntitySensor.Spot> group = new ArrayList<>();
            group.add(origin);
            used[i] = true;

            for (int at = 0; at < group.size(); at++) {
               EntitySensor.Spot current = group.get(at);

               for (int j = 0; j < ordered.size(); j++) {
                  EntitySensor.Spot other = ordered.get(j);
                  if (!used[j] && Math.abs(current.x - other.x) <= 8 && Math.abs(current.y - other.y) <= 8 && Math.abs(current.z - other.z) <= 8) {
                     used[j] = true;
                     group.add(other);
                  }
               }
            }

            EntitySensor.Spot center = evidenceCenter(group);
            String key = "pearl-stasis:" + center.id;
            int strength = group.size() >= 2 ? Clue.PEARL_STASIS.clueJoinValue : Clue.PEARL_STASIS.clueWeight;
            book.canTimeJoin(
               Clue.PEARL_STASIS,
               center.x,
               center.y,
               center.z,
               key,
               strength,
               group.size() == 1 ? "ender pearl held still" : group.size() + " ender pearls held still",
               now
            );
            this.pearlProofs.put(key, now);
         }
      }

      Iterator<Entry<String, Long>> iterator = this.pearlProofs.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry<String, Long> proof = iterator.next();
         if (now < proof.getValue() || now - proof.getValue() > 5000L) {
            book.handleTimeFlag(proof.getKey());
            iterator.remove();
         }
      }
   }

   static boolean canTopMotion(ClientWorld clientWorld, int topMotionValue, int blockY, int blockZ) {
      int topY = clientWorld.getTopY(Type.MOTION_BLOCKING_NO_LEAVES, topMotionValue, blockZ);
      if (topY <= clientWorld.getBottomY()) {
         topY = clientWorld.getTopY(Type.MOTION_BLOCKING, topMotionValue, blockZ);
      }

      return blockY <= 0 && topY - blockY >= 4;
   }

   private static boolean canFlag(List<EntitySensor.Spot> list, EntitySensor.Spot spot, int entitySensorLimit) {
      for (EntitySensor.Spot spot2 : list) {
         if (Math.abs(spot2.x - spot.x) <= entitySensorLimit && Math.abs(spot2.z - spot.z) <= entitySensorLimit) {
            return true;
         }
      }

      return false;
   }

   static void handle(
      List<EntitySensor.Spot> list, int entitySensorValue, int entitySensorLimit, Clue clue, String entitySensorText, SiteBook siteBook, long farmLeashedValue
   ) {
      if (list.size() >= entitySensorValue) {
         ArrayList arrayList = new ArrayList();

         for (EntitySensor.Spot spot : list) {
            if (!canFlag(arrayList, spot, entitySensorLimit * 2)) {
               int entitySensorCounter = 0;

               for (EntitySensor.Spot spot2 : list) {
                  if (Math.abs(spot2.x - spot.x) <= entitySensorLimit
                     && Math.abs(spot2.z - spot.z) <= entitySensorLimit
                     && Math.abs(spot2.y - spot.y) <= entitySensorLimit) {
                     entitySensorCounter++;
                  }
               }

               if (entitySensorCounter >= entitySensorValue) {
                  siteBook.canFlag(clue, spot.x, spot.y, spot.z, entitySensorText + (spot.x >> 4) + "," + (spot.z >> 4), farmLeashedValue);
                  arrayList.add(spot);
               }
            }
         }
      }
   }

   private boolean canPassengerHolder(Entity entity, ClientPlayerEntity player) {
      if (!entity.hasPassenger(player) && player.getVehicle() != entity && !this.farmLeashedUuidSet.contains(entity.getUuid())) {
         return entity instanceof TameableEntity tameableEntity && tameableEntity.isTamed() && tameableEntity.isOwner(player)
            ? true
            : entity instanceof Leashable leashable && leashable.isLeashed() && leashable.getLeashHolder() == player;
      } else {
         return true;
      }
   }

   private boolean isSweepEntity(Entity entity, ClientPlayerEntity player, ClientWorld world, long now) {
      if (entity.isAlive() && !entity.isRemoved()) {
         String id = EntityType.getId(entity.getType()).getPath();
         if (BloodhoundSweepEntityTypes.alwaysExcluded(id)) {
            return false;
         } else if (id.equals("ender_pearl")) {
            return !(entity instanceof ProjectileEntity projectile && projectile.getOwner() == player)
               && this.stationaryPearls.quietFor(entity.getUuid(), entity.getX(), entity.getY(), entity.getZ(), now, 8000L);
         } else if (entity instanceof ArmorStandEntity stand) {
            return !stand.isMarker() && !entity.hasPassenger(player);
         } else if (this.canPassengerHolder(entity, player)) {
            return false;
         } else if (entity instanceof ZombieVillagerEntity zombie && zombie.isConverting()) {
            return true;
         } else if (entity instanceof Bucketable bucketable && bucketable.isFromBucket()) {
            return true;
         } else if (BloodhoundSweepEntityTypes.fixedRelevant(
            id, world.getRegistryKey() == World.OVERWORLD, world.getRegistryKey() == World.END, entity.getBlockY()
         )) {
            return true;
         } else if (entity instanceof TameableEntity tameable && tameable.isTamed()) {
            return true;
         } else if (entity instanceof AbstractHorseEntity horse && horse.isTame()) {
            return true;
         } else {
            return entity instanceof MobEntity mob && mob.hasCustomName() ? true : entity instanceof Leashable leashable && leashable.isLeashed();
         }
      } else {
         return false;
      }
   }

   private static boolean canNitwitNone(VillagerEntity villagerEntity) {
      String idAsString = villagerEntity.getVillagerData().profession().getIdAsString();
      return !idAsString.endsWith(":none") && !idAsString.endsWith(":nitwit");
   }

   public void update() {
      this.sweepCount = 0;
      this.farmLeashedUuidSet.clear();
      this.stationaryVillagers.clear();
      this.stationaryPearls.clear();
      this.naturalMarkers.clear();
      this.hallProofs.clear();
      this.pearlProofs.clear();
      this.builtProofs.clear();
      this.decorProofs.clear();
   }

   static EntitySensor.Spot evidenceCenter(List<EntitySensor.Spot> spots) {
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxY = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;
      int minId = Integer.MAX_VALUE;

      for (EntitySensor.Spot s : spots) {
         minX = Math.min(minX, s.x);
         minY = Math.min(minY, s.y);
         minZ = Math.min(minZ, s.z);
         maxX = Math.max(maxX, s.x);
         maxY = Math.max(maxY, s.y);
         maxZ = Math.max(maxZ, s.z);
         minId = Math.min(minId, s.id);
      }

      if (spots.isEmpty()) {
         throw new IllegalArgumentException("evidence group is empty");
      } else {
         return new EntitySensor.Spot(
            (int)Math.floorDiv((long)minX + maxX, 2L), (int)Math.floorDiv((long)minY + maxY, 2L), (int)Math.floorDiv((long)minZ + maxZ, 2L), false, minId
         );
      }
   }

   private record DecorPoint(EntitySensor.Spot spot, int kind) {
   }

   record Spot(int x, int y, int z, boolean traded, int id) {
      Spot(int x, int y, int z, boolean traded) {
         this(x, y, z, traded, 0);
      }
   }
}
