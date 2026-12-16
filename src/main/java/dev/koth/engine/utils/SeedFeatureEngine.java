/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.intprovider.IntProvider;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.WorldView;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.placementmodifier.AbstractCountPlacementModifier;
import net.minecraft.world.gen.placementmodifier.HeightRangePlacementModifier;
import net.minecraft.world.gen.placementmodifier.HeightmapPlacementModifier;
import net.minecraft.world.gen.placementmodifier.PlacementModifier;
import net.minecraft.world.gen.placementmodifier.RarityFilterPlacementModifier;
import net.minecraft.world.gen.placementmodifier.SquarePlacementModifier;

public final class SeedFeatureEngine {
    private Registry<PlacedFeature> placedFeatureRegistry;
    private Map<RegistryKey<PlacedFeature>, int[]> featureIndexMap;
    private DynamicRegistryManager dynamicRegistryManager;

    private boolean containsFeature(List<RegistryEntry<PlacedFeature>> list2, RegistryEntry<PlacedFeature> registryEntry) {
        Optional optional = registryEntry.getKey();
        if (optional.isEmpty()) {
            return list2.contains(registryEntry);
        }
        for (RegistryEntry<PlacedFeature> registryEntry2 : list2) {
            if (!((Boolean)registryEntry2.getKey().map(key -> key == optional.get()).orElse(false)).booleanValue()) continue;
            return true;
        }
        return false;
    }

    private Heightmap.Type normalizeHeightmapType(Heightmap.Type worldSurface) {
        if (worldSurface == null) {
            return Heightmap.Type.WORLD_SURFACE;
        }
        switch (worldSurface) {
            case WORLD_SURFACE_WG: {
                return Heightmap.Type.WORLD_SURFACE;
            }
            case OCEAN_FLOOR_WG: {
                return Heightmap.Type.OCEAN_FLOOR;
            }
        }
        return worldSurface;
    }

    private List<PlacementModifier> getPlacementModifiers(PlacedFeature placedFeature) {
        try {
            for (Field field : placedFeature.getClass().getDeclaredFields()) {
                List list;
                if (!List.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object obj = field.get(placedFeature);
                if (!(obj instanceof List) || !(list = (List)obj).isEmpty() && !(list.get(0) instanceof PlacementModifier)) continue;
                return (List)obj;
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return null;
    }

    private void buildFeatureIndex(DynamicRegistryManager dynamicRegistryManager) {
        if (dynamicRegistryManager != this.dynamicRegistryManager || this.featureIndexMap == null) {
            this.dynamicRegistryManager = dynamicRegistryManager;
            this.featureIndexMap = new HashMap<RegistryKey<PlacedFeature>, int[]>();
            try {
                this.placedFeatureRegistry = dynamicRegistryManager.getOrThrow(RegistryKeys.PLACED_FEATURE);
                Registry orThrow = dynamicRegistryManager.getOrThrow(RegistryKeys.BIOME);
                ArrayList arrayList = new ArrayList();
                for (Biome biome : (Iterable<Biome>)(Object)(orThrow)) {
                    List features = biome.getGenerationSettings().getFeatures();
                    for (int i = 0; i < features.size(); ++i) {
                        while (arrayList.size() <= i) {
                            arrayList.add(new ArrayList());
                        }
                        List list = (List)arrayList.get(i);
                        Object obj = features.get(i);
                        for (RegistryEntry<PlacedFeature> registryEntry : this.toEntryList(obj)) {
                            if (this.containsFeature(list, registryEntry)) continue;
                            list.add(registryEntry);
                        }
                    }
                }
                for (int j = 0; j < arrayList.size(); ++j) {
                    List list2 = (List)arrayList.get(j);
                    for (int m = 0; m < list2.size(); ++m) {
                        int throwDynamicValue = j;
                        int throwDynamicValue2 = m;
                        ((RegistryEntry)list2.get(m)).getKey().ifPresent(obj2 -> this.featureIndexMap.putIfAbsent((RegistryKey<PlacedFeature>)((RegistryKey)obj2), new int[]{throwDynamicValue, throwDynamicValue2}));
                    }
                }
            } catch (Throwable throwable) {
                // empty catch block
            }
        }
    }

   public static Long parseSeed(String hashCodeText) {
      if (hashCodeText == null) {
         return null;
      } else {
         String trim = hashCodeText.trim();
         if (trim.isEmpty()) {
            return null;
         } else {
            try {
               return Long.parseLong(trim);
            } catch (NumberFormatException var3) {
               return (long)trim.hashCode();
            }
         }
      }
   }

    private Iterable<RegistryEntry<PlacedFeature>> toEntryList(Object obj) {
        if (obj instanceof Iterable) {
            Iterable iterable = (Iterable)obj;
            ArrayList<RegistryEntry<PlacedFeature>> arrayList = new ArrayList<RegistryEntry<PlacedFeature>>();
            for (Object iterableItem : iterable) {
                if (!(iterableItem instanceof RegistryEntry)) continue;
                RegistryEntry registryEntry = (RegistryEntry)iterableItem;
                arrayList.add((RegistryEntry<PlacedFeature>)registryEntry);
            }
            return arrayList;
        }
        return List.of();
    }

    private int getCountFromModifier(PlacementModifier placementModifier, Random random) {
        try {
            for (Field field : placementModifier.getClass().getDeclaredFields()) {
                if (!IntProvider.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object object = field.get(placementModifier);
                if (!(object instanceof IntProvider)) continue;
                IntProvider intProvider = (IntProvider)object;
                return Math.max(0, intProvider.get(random));
            }
            int int2 = this.getFirstIntField(placementModifier);
            if (int2 > 0) {
                return int2;
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return 1;
    }

    private void applyPlacementModifier(PlacementModifier placementModifier, Random random, BlockPos pos2, WorldView worldView, List<BlockPos> list) {
        if (!(placementModifier instanceof AbstractCountPlacementModifier)) {
            if (placementModifier instanceof RarityFilterPlacementModifier) {
                int int2 = this.getFirstIntField(placementModifier);
                if (int2 > 0 && random.nextFloat() < 1.0f / (float)int2) {
                    list.add(pos2);
                }
            } else if (placementModifier instanceof SquarePlacementModifier) {
                int x = pos2.getX() + random.nextInt(16);
                int z = pos2.getZ() + random.nextInt(16);
                list.add(new BlockPos(x, pos2.getY(), z));
            } else if (placementModifier instanceof HeightmapPlacementModifier) {
                Heightmap.Type worldSurface = this.normalizeHeightmapType(this.getHeightmapType(placementModifier));
                Chunk chunk = worldView.getChunk(pos2.getX() >> 4, pos2.getZ() >> 4);
                int sampleHeightmap = chunk.sampleHeightmap(worldSurface, pos2.getX(), pos2.getZ());
                list.add(new BlockPos(pos2.getX(), sampleHeightmap, pos2.getZ()));
            } else if (placementModifier instanceof HeightRangePlacementModifier) {
                int bottomY = worldView.getBottomY();
                int maxHeight = Math.max(1, worldView.getHeight());
                list.add(new BlockPos(pos2.getX(), bottomY + random.nextInt(maxHeight), pos2.getZ()));
            } else {
                list.add(pos2);
            }
        } else {
            int heightmapSampleLimit = this.getCountFromModifier(placementModifier, random);
            for (int i = 0; i < heightmapSampleLimit; ++i) {
                list.add(pos2);
            }
        }
    }

    private int getFirstIntField(PlacementModifier placementModifier) {
        try {
            for (Field field : placementModifier.getClass().getDeclaredFields()) {
                if (field.getType() != Integer.TYPE) continue;
                field.setAccessible(true);
                return field.getInt(placementModifier);
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return 0;
    }

    public List<BlockPos> computeFeaturePositions(WorldView worldView, DynamicRegistryManager dynamicRegistryManager, long seedDecoratorValue, int seedDecoratorValue2, int seedDecoratorValue3, RegistryKey<PlacedFeature> registryKey) {
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        try {
            this.buildFeatureIndex(dynamicRegistryManager);
            if (this.placedFeatureRegistry == null) {
                return arrayList;
            }
            int[] seedDecoratorValues = this.featureIndexMap.get(registryKey);
            if (seedDecoratorValues == null) {
                return arrayList;
            }
            PlacedFeature orthrow = (PlacedFeature)this.placedFeatureRegistry.get(registryKey);
            if (orthrow == null) {
                return arrayList;
            }
            List<PlacementModifier> list = this.getPlacementModifiers(orthrow);
            if (list == null) {
                return arrayList;
            }
            int x = seedDecoratorValue2 << 4;
            int z = seedDecoratorValue3 << 4;
            ChunkRandom chunkRandom = new ChunkRandom((Random)new CheckedRandom(0L));
            long setPopulationSeed = chunkRandom.setPopulationSeed(seedDecoratorValue, x, z);
            chunkRandom.setDecoratorSeed(setPopulationSeed, seedDecoratorValues[1], seedDecoratorValues[0]);
            ArrayList<BlockPos> supplier = new ArrayList<BlockPos>();
            supplier.add(new BlockPos(x, 0, z));
            for (PlacementModifier placementModifier : list) {
                ArrayList<BlockPos> arrayList3 = new ArrayList<BlockPos>();
                for (BlockPos blockPos : supplier) {
                    this.applyPlacementModifier(placementModifier, (Random)chunkRandom, blockPos, worldView, arrayList3);
                }
                supplier = arrayList3;
                if (!arrayList3.isEmpty()) continue;
                break;
            }
            arrayList.addAll(supplier);
        } catch (Throwable throwable) {
            // empty catch block
        }
        return arrayList;
    }

    private Heightmap.Type getHeightmapType(PlacementModifier placementModifier) {
        try {
            for (Field field : placementModifier.getClass().getDeclaredFields()) {
                if (field.getType() != Heightmap.Type.class) continue;
                field.setAccessible(true);
                return (Heightmap.Type)field.get(placementModifier);
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return Heightmap.Type.WORLD_SURFACE;
    }
}

