/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.C2Assets;
import dev.koth.engine.utils.C2Butterfly;
import dev.koth.engine.utils.C2Clips;
import dev.koth.engine.utils.C2Cues;
import dev.koth.engine.utils.C2Knife;
import dev.koth.engine.utils.C2Model;
import dev.koth.engine.utils.KnifeSoundCues;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.Reference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.sound.sampled.AudioFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.sound.StaticSound;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBVorbis;
import org.lwjgl.stb.STBVorbisInfo;
import org.lwjgl.system.MemoryStack;

public final class C2PackAudio {
    static final String SOUNDS_PACK = "sounds/c2pack/";
    private static volatile Map<String, Pack> packBadMap;
    private static long decoded;
    public static final String KNIFE_PACKS = "knife_packs";
    static final Pattern compile;
    static final Pattern c2PackPattern;
    private static long played;
    private static CompletableFuture<Void> runAsync;
    static final Pattern pattern;
    private static final ExecutorService threadExecutor;
    private static long packMuchTime;
    private static final List<String> KOTHENGINE_OGG_ITEMS;
    private static final Map<String, Integer> KOTHENGINE_OGG_MAP;
    public static final String PACK = "c2pack|";

    public static synchronized void updateMuchPack() {
        packMuchTime = 0L;
    }

    public static String formatCompile(String compileText) {
        if (compileText != null && !compileText.contains("..") && !compileText.contains("//")) {
            Matcher matcher = c2PackPattern.matcher(compileText);
            return matcher.matches() ? matcher.group(1) + ":" + matcher.group(3) : null;
        }
        return null;
    }

    public static String formatText(String c2PackText, String c2PackText2) {
        return PACK + c2PackText + "|" + c2PackText2;
    }

    static synchronized String formatKothengineOgg(Identifier id) {
        if (id != null && "kothengine".equals(id.getNamespace())) {
            Matcher matcher = pattern.matcher(id.getPath());
            if (!matcher.matches()) {
                return null;
            }
            int int2 = Integer.parseInt(matcher.group(1));
            return int2 < KOTHENGINE_OGG_ITEMS.size() ? KOTHENGINE_OGG_ITEMS.get(int2) : null;
        }
        return null;
    }

    public static boolean canPack(String packText) {
        return packText != null && packText.startsWith(PACK);
    }

    public static List<Path> getLinksNofollow(Path path) {
        ArrayList<Path> arrayList = new ArrayList<Path>();
        if (path != null && Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path);){
                for (Path resolve : directoryStream) {
                    long filesSize;
                    if (C2PackAudio.formatCompileForString(resolve.getFileName().toString()) == null || !Files.isRegularFile(resolve, LinkOption.NOFOLLOW_LINKS) || (filesSize = Files.size(resolve)) <= 0L || filesSize > 0x4000000L) continue;
                    arrayList.add(resolve);
                }
            } catch (IOException | RuntimeException e) {
                return new ArrayList<Path>();
            }
            arrayList.sort((obj, obj2) -> ((Path)obj).getFileName().toString().compareTo(((Path)obj2).getFileName().toString()));
            return arrayList.size() > 8 ? new ArrayList<Path>(arrayList.subList(0, 8)) : arrayList;
        }
        return arrayList;
    }

    public static List<C2Cues.Contact> getTimeEffect(List<C2Model.Cue> list, float effectValue, Function<String, String> function) {
        if (list != null && !list.isEmpty()) {
            ArrayList<C2Cues.Contact> arrayList = new ArrayList<C2Cues.Contact>();
            float effectValue2 = C2PackAudio.getAmount();
            for (C2Model.Cue cue : list) {
                String apply;
                if (cue.time() < 0.0f || cue.time() > effectValue || (apply = function.apply(cue.effect())) == null) continue;
                arrayList.add(new C2Cues.Contact(cue.time(), apply, effectValue2, 1.0f));
            }
            return arrayList.isEmpty() ? null : List.copyOf(arrayList);
        }
        return null;
    }

    public static List<C2Model.Cue> getEffectTime(List<C2Model.Cue> list, float effectLimit, float wrapDegreesBound) {
        if (list != null && !list.isEmpty()) {
            float effectFactor = effectLimit > 0.0f && wrapDegreesBound > 0.0f ? wrapDegreesBound / effectLimit : 1.0f;
            ArrayList<C2Model.Cue> arrayList = new ArrayList<C2Model.Cue>(list.size());
            for (C2Model.Cue cue : list) {
                arrayList.add(new C2Model.Cue(effectFactor == 1.0f ? cue.time() : Math.min(wrapDegreesBound, cue.time() * effectFactor), cue.effect()));
            }
            return List.copyOf(arrayList);
        }
        return List.of();
    }

    public static boolean canDeploySwish(String deploySwishText) {
        boolean deploySwishFlag;
        boolean bl = deploySwishFlag = "deploy".equals(deploySwishText) || "deploy_butterfly".equals(deploySwishText);
        if (!deploySwishFlag && !"swish".equals(deploySwishText)) {
            return false;
        }
        if (packBadMap != null && C2Butterfly.isC2ButterflyActive()) {
            C2Model c2Model;
            C2Knife playerHand = C2Butterfly.getPlayerHand();
            if (playerHand == null) {
                return false;
            }
            C2Assets.Loaded supplyAsync = C2Assets.getSupplyAsync(playerHand);
            C2Model c2Model2 = c2Model = supplyAsync == null ? null : supplyAsync.model();
            return C2PackAudio.canUnmodifiableClassics(playerHand, c2Model, deploySwishFlag ? (c2Model == null ? playerHand.formatDrawAngel() : C2Clips.formatDrawUnmodifiable(playerHand, c2Model)) : "melee_*");
        }
        return false;
    }

    public static C2Knife getButterflyEmerald(C2Knife c2Knife) {
        return c2Knife == C2Knife.BUTTERFLY ? C2Knife.BUTTERFLY_EMERALD : null;
    }

    private C2PackAudio() {
    }

    public static boolean canSoundsPack(Identifier id) {
        return id != null && "kothengine".equals(id.getNamespace()) && id.getPath().startsWith(SOUNDS_PACK);
    }

    public static Map<String, String> getUnmodifiableMap(List<String> list) {
        LinkedHashMap<String, String> linkedHashMap = new LinkedHashMap<String, String>();
        LinkedHashMap linkedHashMap2 = new LinkedHashMap();
        for (String unmodifiableText : list) {
            LinkedHashMap<String, String> linkedHashMap3;
            String string = C2PackAudio.formatCompile(unmodifiableText);
            if (string == null || (linkedHashMap3 = unmodifiableText.contains("/knife_sounds/") ? linkedHashMap : linkedHashMap2).size() >= 2048) continue;
            linkedHashMap3.putIfAbsent(string, unmodifiableText);
        }
        LinkedHashMap<String, String> linkedHashMap4 = new LinkedHashMap<String, String>(linkedHashMap);
        for (Map.Entry entry : (Iterable<Map.Entry>)(Object)(linkedHashMap2.entrySet())) {
            if (linkedHashMap4.size() >= 2048) continue;
            linkedHashMap4.putIfAbsent((String)entry.getKey(), (String)entry.getValue());
        }
        return Collections.unmodifiableMap(linkedHashMap4);
    }

    public static Path getResolve() {
        return FabricLoader.getInstance().getConfigDir().resolve("kothengine").resolve(KNIFE_PACKS);
    }

    public static synchronized String formatDecodedPlayed() {
        return "played=" + played + " decoded=" + decoded + " slots=" + KOTHENGINE_OGG_ITEMS.size();
    }

    public static synchronized void updateAsyncRun() {
        if (runAsync == null) {
            runAsync = CompletableFuture.runAsync(() -> {
                Map<String, Pack> unmodifiableMap2;
                try {
                    unmodifiableMap2 = C2PackAudio.getUnmodifiableMap(C2PackAudio.getResolve());
                } catch (RuntimeException e) {
                    System.err.println("[C" + String.valueOf(e));
                    unmodifiableMap2 = Map.of();
                }
                packBadMap = unmodifiableMap2;
                int asyncRunTotal = 0;
                for (Pack pack : unmodifiableMap2.values()) {
                    asyncRunTotal += pack.entries().size();
                }
            }, threadExecutor);
        }
    }

    public static CompletableFuture<StaticSound> getSupplyAsync(Identifier id) {
        String packKnifeText = C2PackAudio.formatKothengineOgg(id);
        return CompletableFuture.supplyAsync(() -> {
            try {
                if (packKnifeText == null) {
                    throw new IOException("Unknown knife pack sound " + String.valueOf(id));
                }
                Class<C2PackAudio> clazz = C2PackAudio.class;
                synchronized (C2PackAudio.class) {
                    if (packMuchTime > 0x8000000L) {
                        throw new IOException("Knife pack sounds use too much memory");
                    }
                    // ** MonitorExit[var2_2] (shouldn't be in output)
                    Pcm packKnife = C2PackAudio.getPackKnife(packKnifeText);
                    Class<C2PackAudio> clazz2 = C2PackAudio.class;
                    synchronized (C2PackAudio.class) {
                        ++decoded;
                        packMuchTime += (long)packKnife.data().limit();
                        // ** MonitorExit[var3_5] (shouldn't be in output)
                        return new StaticSound(packKnife.data(), packKnife.format());
                    }
                }
            } catch (IOException | RuntimeException e) {
                System.err.println("[C" + packKnifeText + ": " + String.valueOf(e));
                throw new CompletionException(e);
            }
        }, threadExecutor);
    }

    static String formatText(Map<String, Pack> map, String c2PackText, String c2PackText2) {
        if (map != null && c2PackText2 != null) {
            Pack pack2;
            Pack pack = pack2 = c2PackText == null ? null : map.get(c2PackText);
            if (pack2 != null && pack2.entries().containsKey(c2PackText2)) {
                return C2PackAudio.formatText(pack2.name(), c2PackText2);
            }
            for (Pack pack3 : map.values()) {
                if (!pack3.entries().containsKey(c2PackText2)) continue;
                return C2PackAudio.formatText(pack3.name(), c2PackText2);
            }
            return null;
        }
        return null;
    }

    static Pcm getPackKnife(String packKnifeText) throws IOException {
        byte[] packKnifeBytes;
        String packKnifeText2;
        String substring = packKnifeText.substring(PACK.length());
        int indexOf = substring.indexOf(124);
        if (indexOf < 0) {
            throw new IOException("Bad knife pack key");
        }
        Map<String, Pack> packBadMap2 = packBadMap;
        Pack pack = packBadMap2 == null ? null : packBadMap2.get(substring.substring(0, indexOf));
        String string = packKnifeText2 = pack == null ? null : pack.entries().get(substring.substring(indexOf + 1));
        if (packKnifeText2 == null) {
            throw new IOException("Knife pack sound missing");
        }
        try (ZipFile zipFile = new ZipFile(pack.zip().toFile());){
            ZipEntry zipEntry = zipFile.getEntry(packKnifeText2);
            if (zipEntry == null) {
                throw new IOException("Knife pack sound missing");
            }
            try (InputStream inputStream = zipFile.getInputStream(zipEntry);){
                packKnifeBytes = inputStream.readNBytes(0x200001);
            }
        }
        if ((long)packKnifeBytes.length > 0x200000L) {
            throw new IOException("Knife pack sound is too big");
        }
        return C2PackAudio.getStbVorbis(packKnifeBytes);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    static Pcm getStbVorbis(byte[] stbVorbisBytes) throws IOException {
        Pcm stbVorbis;
        block13: {
            ByteBuffer allocateDirect = ByteBuffer.allocateDirect(stbVorbisBytes.length);
            allocateDirect.put(stbVorbisBytes).flip();
            try (MemoryStack stackPush = MemoryStack.stackPush();){
                IntBuffer mallocInt = stackPush.mallocInt(1);
                long stb_vorbis_open_memory = STBVorbis.stb_vorbis_open_memory((ByteBuffer)allocateDirect, (IntBuffer)mallocInt, null);
                if (stb_vorbis_open_memory == 0L) {
                    throw new IOException("Not a valid ogg (" + mallocInt.get(0) + ")");
                }
                try {
                    STBVorbisInfo stb_vorbis_get_info = STBVorbis.stb_vorbis_get_info((long)stb_vorbis_open_memory, (STBVorbisInfo)STBVorbisInfo.malloc((MemoryStack)stackPush));
                    int channels = stb_vorbis_get_info.channels();
                    int sample_rate = stb_vorbis_get_info.sample_rate();
                    if (channels >= 1 && channels <= 2 && sample_rate >= 8000 && sample_rate <= 96000) {
                        long stbVorbisFactor = STBVorbis.stb_vorbis_stream_length_in_samples((long)stb_vorbis_open_memory);
                        long stbVorbisValue = stbVorbisFactor * (long)channels * 2L;
                        if (stbVorbisFactor > 0L && stbVorbisValue <= 0x800000L) {
                            ByteBuffer order = ByteBuffer.allocateDirect((int)stbVorbisValue).order(ByteOrder.nativeOrder());
                            int stbVorbisFactor2 = STBVorbis.stb_vorbis_get_samples_short_interleaved((long)stb_vorbis_open_memory, (int)channels, (ShortBuffer)order.asShortBuffer());
                            if (stbVorbisFactor2 <= 0) {
                                throw new IOException("Knife pack sound is empty");
                            }
                            order.limit(Math.min(order.capacity(), stbVorbisFactor2 * channels * 2));
                            AudioFormat audioFormat = new AudioFormat(sample_rate, 16, channels, true, ByteOrder.nativeOrder() == ByteOrder.BIG_ENDIAN);
                            stbVorbis = new Pcm(order, audioFormat);
                            break block13;
                        }
                        throw new IOException("Knife pack sound is too long");
                    }
                    throw new IOException("Unsupported ogg format");
                } finally {
                    STBVorbis.stb_vorbis_close((long)stb_vorbis_open_memory);
                    Reference.reachabilityFence(allocateDirect);
                }
            }
        }
        return stbVorbis;
    }

    static C2Model.Clip getModelUnmodifiable(C2Knife c2Knife, C2Model.Clip clip) {
        C2Knife butterflyEmerald = C2PackAudio.getButterflyEmerald(c2Knife);
        if (butterflyEmerald == null) {
            return null;
        }
        C2Assets.handleSupplyAsync(butterflyEmerald);
        C2Assets.Loaded supplyAsync = C2Assets.getSupplyAsync(c2Knife);
        C2Assets.Loaded supplyAsync2 = C2Assets.getSupplyAsync(butterflyEmerald);
        if (supplyAsync2 == null) {
            return null;
        }
        String formatInspectDraw = C2Clips.formatInspectDraw(c2Knife, supplyAsync == null ? null : supplyAsync.model(), clip.name(), butterflyEmerald, supplyAsync2.model());
        return formatInspectDraw == null ? null : supplyAsync2.model().unmodifiableMap.get(formatInspectDraw);
    }

    public static List<C2Cues.Contact> getLengthCues(C2Knife c2Knife, C2Model.Clip clip) {
        if (c2Knife != null && clip != null && C2PackAudio.isBadPack()) {
            Map<String, Pack> packBadMap2 = packBadMap;
            if (!c2Knife.isClassics()) {
                return C2PackAudio.getTimeEffect(clip.cues(), clip.length(), lengthCuesText -> C2PackAudio.formatText(packBadMap2, c2Knife.classics, lengthCuesText));
            }
            C2Model.Clip modelUnmodifiable = C2PackAudio.getModelUnmodifiable(c2Knife, clip);
            if (modelUnmodifiable == null) {
                return null;
            }
            String classics = C2PackAudio.getButterflyEmerald((C2Knife)c2Knife).classics;
            return C2PackAudio.getTimeEffect(C2PackAudio.getEffectTime(modelUnmodifiable.cues(), modelUnmodifiable.length(), clip.length()), clip.length(), all -> C2PackAudio.formatText(packBadMap2, classics, all));
        }
        return null;
    }

    public static boolean isBadPack() {
        Map<String, Pack> packBadMap2 = packBadMap;
        if (packBadMap2 == null) {
            C2PackAudio.updateAsyncRun();
        }
        return packBadMap2 != null && !packBadMap2.isEmpty();
    }

    static String formatCompileForString(String compileText) {
        if (compileText == null) {
            return null;
        }
        Matcher matcher = compile.matcher(compileText);
        return matcher.matches() ? matcher.group(1) : null;
    }

    static Map<String, String> getMap(ZipFile zipFile) {
        ArrayList<String> arrayList = new ArrayList<String>();
        Enumeration<? extends ZipEntry> entries = zipFile.entries();
        int c2PackCounter = 0;
        while (entries.hasMoreElements() && c2PackCounter++ < 8192) {
            ZipEntry randomElement = entries.nextElement();
            if (randomElement.isDirectory()) continue;
            arrayList.add(randomElement.getName());
        }
        return C2PackAudio.getUnmodifiableMap(arrayList);
    }

    public static synchronized Identifier getIdentifier(String identifierText) {
        Integer kothengine_ogg_map = KOTHENGINE_OGG_MAP.get(identifierText);
        if (kothengine_ogg_map == null) {
            if (KOTHENGINE_OGG_ITEMS.size() >= 16384) {
                return null;
            }
            kothengine_ogg_map = KOTHENGINE_OGG_ITEMS.size();
            KOTHENGINE_OGG_ITEMS.add(identifierText);
            KOTHENGINE_OGG_MAP.put(identifierText, kothengine_ogg_map);
        }
        return Identifier.of((String)"kothengine", (String)("c2pack/" + kothengine_ogg_map));
    }

    public static synchronized void updatePlayed() {
        ++played;
    }

    public static Map<String, Pack> getUnmodifiableMap(Path path) {
        LinkedHashMap<String, Pack> linkedHashMap = new LinkedHashMap<String, Pack>();
        for (Path path2 : C2PackAudio.getLinksNofollow(path)) {
            String formatCompile = C2PackAudio.formatCompileForString(path2.getFileName().toString());
            try (ZipFile zipFile = new ZipFile(path2.toFile());){
                Map<String, String> map = C2PackAudio.getMap(zipFile);
                if (map.isEmpty()) continue;
                linkedHashMap.put(formatCompile, new Pack(formatCompile, path2, map));
            } catch (IOException | RuntimeException e) {
                System.err.println("[C" + String.valueOf(path2.getFileName()) + ": " + String.valueOf(e));
            }
        }
        return Collections.unmodifiableMap(linkedHashMap);
    }

    public static boolean canUnmodifiableClassics(C2Knife c2Knife, C2Model c2Model, String unmodifiableClassicsText) {
        if (c2Knife == null || unmodifiableClassicsText == null || !C2PackAudio.isBadPack()) {
            return false;
        }
        if (c2Model == null) {
            return !c2Knife.isClassics() && packBadMap.get(c2Knife.classics) != null;
        }
        if (unmodifiableClassicsText.endsWith("*")) {
            String substring = unmodifiableClassicsText.substring(0, unmodifiableClassicsText.length() - 1);
            for (C2Model.Clip clip : c2Model.unmodifiableMap.values()) {
                List<C2Cues.Contact> lengthCues;
                if (!clip.name().startsWith(substring) || !c2Knife.isEndsWith(clip.name()) || (lengthCues = C2PackAudio.getLengthCues(c2Knife, clip)) == null || lengthCues.isEmpty()) continue;
                return true;
            }
            return false;
        }
        List<C2Cues.Contact> lengthCues2 = C2PackAudio.getLengthCues(c2Knife, c2Model.unmodifiableMap.get(unmodifiableClassicsText));
        return lengthCues2 != null && !lengthCues2.isEmpty();
    }

    static synchronized long getMuchPack() {
        return packMuchTime;
    }

    public static float getAmount() {
        float c2PackLimit = KnifeSoundCues.getAmount(0.8);
        return c2PackLimit > 0.0f ? 0.7f / c2PackLimit : 0.7f;
    }

    static {
        compile = Pattern.compile("kothknives-knives-([a-z0-9_-]{1,32})\\.zip");
        c2PackPattern = Pattern.compile("assets/([a-z0-9_]+)/(knife_sounds|sounds)/([a-z0-9_./-]+)\\.ogg");
        pattern = Pattern.compile("sounds/c2pack/(\\d{1,5})\\.ogg");
        threadExecutor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "Koth knife pack audio");
            thread.setDaemon(true);
            thread.setPriority(4);
            return thread;
        });
        KOTHENGINE_OGG_ITEMS = new ArrayList<String>();
        KOTHENGINE_OGG_MAP = new HashMap<String, Integer>();
    }

    public record Pack(String name, Path zip, Map<String, String> entries) {
    }

    record Pcm(ByteBuffer data, AudioFormat format) {
    }
}

