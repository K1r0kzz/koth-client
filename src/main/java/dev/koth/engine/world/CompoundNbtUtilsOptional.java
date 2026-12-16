/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.world;

import dev.koth.engine.utils.DisabledMaskData;
import dev.koth.engine.world.ElseBuilder;
import dev.koth.engine.world.UnparseableSuchUtils;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public final class CompoundNbtUtilsOptional {
    private CompoundNbtUtilsOptional() {
    }

    public static ElseBuilder getPaletteCompound(Path path) throws IOException {
        NbtCompound compressed = NbtIo.readCompressed((Path)path, (NbtSizeTracker)NbtSizeTracker.ofUnlimitedBytes());
        NbtCompound nbtCompound = compressed.contains("Schematic") ? compressed.getCompoundOrEmpty("Schematic") : compressed;
        int short2 = CompoundNbtUtilsOptional.getShort(nbtCompound, "Width");
        int short3 = CompoundNbtUtilsOptional.getShort(nbtCompound, "Height");
        int short4 = CompoundNbtUtilsOptional.getShort(nbtCompound, "Length");
        if (short2 > 0 && short3 > 0 && short4 > 0) {
            NbtCompound compoundOrEmpty = nbtCompound.getCompoundOrEmpty("Blocks");
            NbtCompound nbtCompound2 = compoundOrEmpty.contains("Palette") ? compoundOrEmpty.getCompoundOrEmpty("Palette") : nbtCompound.getCompoundOrEmpty("Palette");
            byte[] paletteCompoundBytes = compoundOrEmpty.contains("Data") ? compoundOrEmpty.getByteArray("Data").orElse(new byte[0]) : nbtCompound.getByteArray("BlockData").orElse(new byte[0]);
            ArrayList<String> arrayList = new ArrayList<String>();
            int paletteCompoundBound = -1;
            for (Object paletteCompoundText : nbtCompound2.getKeys()) {
                paletteCompoundBound = Math.max(paletteCompoundBound, nbtCompound2.getInt((String)paletteCompoundText).orElse(0));
            }
            BlockState[] blockStates = new BlockState[paletteCompoundBound + 1];
            for (String getKeysItem : nbtCompound2.getKeys()) {
                Optional optional;
                int orElse = nbtCompound2.getInt(getKeysItem).orElse(0);
                if (orElse < 0 || orElse >= blockStates.length) continue;
                String moneyEnoughText = getKeysItem.contains("[") ? getKeysItem.substring(0, getKeysItem.indexOf(91)) : getKeysItem;
                Identifier tryParse = Identifier.tryParse((String)moneyEnoughText);
                Optional optional2 = optional = tryParse == null ? Optional.empty() : Registries.BLOCK.getOptionalValue(tryParse);
                if (optional.isPresent()) {
                    blockStates[orElse] = UnparseableSuchUtils.getPropertyUnparseable((Block)optional.get(), getKeysItem, (prop, blk, reason, val) -> {});
                    continue;
                }
                blockStates[orElse] = null;
                if ("minecraft:air".equals(moneyEnoughText) || arrayList.contains(moneyEnoughText)) continue;
                arrayList.add(moneyEnoughText);
            }
            int paletteCompoundSize = short2 * short3 * short4;
            int[] ints = new int[paletteCompoundSize];
            int paletteCompoundCounter = 0;
            int paletteCompoundCounter2 = 0;
            while (paletteCompoundCounter2 < paletteCompoundSize && paletteCompoundCounter < paletteCompoundBytes.length) {
                int paletteCompoundValue = 0;
                int paletteCompoundTotal = 0;
                while (paletteCompoundCounter < paletteCompoundBytes.length) {
                    byte paletteCompoundValue2 = paletteCompoundBytes[paletteCompoundCounter++];
                    paletteCompoundValue |= (paletteCompoundValue2 & 0x7F) << paletteCompoundTotal;
                    if ((paletteCompoundValue2 & 0x80) != 0 && (paletteCompoundTotal += 7) <= 35) continue;
                }
                ints[paletteCompoundCounter2++] = paletteCompoundValue;
            }
            LinkedHashMap<Block, Integer> linkedHashMap = new LinkedHashMap<Block, Integer>();
            int paletteCompoundCounter3 = 0;
            for (int i = 0; i < paletteCompoundSize; ++i) {
                BlockState blockState;
                int index = ints[i];
                BlockState blockState2 = blockState = index >= 0 && index < blockStates.length ? blockStates[index] : null;
                if (blockState == null || blockState.isAir()) continue;
                linkedHashMap.merge(blockState.getBlock(), 1, (obj, obj2) -> Integer.sum((Integer)obj, (Integer)obj2));
                ++paletteCompoundCounter3;
            }
            HashMap<Integer, Integer> hashMap = new HashMap<Integer, Integer>();
            NbtList nbtList = compoundOrEmpty.contains("BlockEntities") ? compoundOrEmpty.getListOrEmpty("BlockEntities") : nbtCompound.getListOrEmpty("BlockEntities");
            for (int j = 0; j < nbtList.size(); ++j) {
                NbtCompound nbtCompound3;
                int[] disabledSlots;
                int[] orElse3;
                NbtCompound orElse2 = nbtList.getCompound(j).orElse(null);
                if (orElse2 == null || (orElse3 = (int[])orElse2.getIntArray("Pos").orElse(null)) == null || orElse3.length < 3 || (disabledSlots = (int[])(nbtCompound3 = orElse2.contains("Data") ? orElse2.getCompoundOrEmpty("Data") : orElse2).getIntArray("disabled_slots").orElse(null)) == null) continue;
                int paletteCompoundLimit = orElse3[0];
                int paletteCompoundLimit2 = orElse3[1];
                int paletteCompoundLimit3 = orElse3[2];
                if (paletteCompoundLimit < 0 || paletteCompoundLimit2 < 0 || paletteCompoundLimit3 < 0 || paletteCompoundLimit >= short2 || paletteCompoundLimit2 >= short3 || paletteCompoundLimit3 >= short4) continue;
                hashMap.put((paletteCompoundLimit2 * short4 + paletteCompoundLimit3) * short2 + paletteCompoundLimit, DisabledMaskData.getValue(disabledSlots));
            }
            ArrayList<ElseBuilder.Region> arrayList2 = new ArrayList<ElseBuilder.Region>();
            arrayList2.add(new ElseBuilder.Region(0, 0, 0, short2, short3, short4, blockStates, ints, hashMap));
            String replaceFirst = path.getFileName().toString().replaceFirst("\\.(schem|schematic)$", "");
            return new ElseBuilder(replaceFirst, short2, short3, short4, arrayList2, linkedHashMap, paletteCompoundCounter3, arrayList);
        }
        throw new IllegalStateException("Invalid schem dimensions");
    }

    private static int getShort(NbtCompound nbtCompound, String shortText) {
        return nbtCompound.getShort(shortText).map(Short::intValue).or(() -> nbtCompound.getInt(shortText)).orElse(0);
    }
}

