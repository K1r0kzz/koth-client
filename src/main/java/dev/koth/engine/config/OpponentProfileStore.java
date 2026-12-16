/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.config;

import dev.koth.engine.config.HabitsRecordJsonCodec;
import dev.koth.engine.utils.DirExtractionUtils;
import dev.koth.engine.utils.HabitsRecordData;
import dev.koth.engine.utils.MinVec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;

public final class OpponentProfileStore {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[a-z0-9_]{3,16}");
    private final ConcurrentLinkedQueue<Loaded> load;
    private final LinkedHashMap<String, Entry> entriesByName = new LinkedHashMap(16, 0.75f, true);
    private static final String WORKER_THREAD_NAME = "koth-bot-learn";
    private static final String JSON_EXTENSION = ".json";
    private final ConcurrentLinkedQueue<Entry> retryQueue;
    private boolean persistenceEnabled;
    private static final int FORMAT_VERSION = 1;
    private final Supplier<Path> dir;
    private static final Pattern PROFILE_KEY_PATTERN = Pattern.compile("o_[a-z0-9_]{3,16}");
    private volatile int off = -1;
    private final Executor io;
    private static final String TEMP_FILE_SUFFIX = ".json.tmp";
    private final LongSupplier clockMs;
    private boolean hasSavedOnce;
    private static final Pattern PLAYER_FILE_PATTERN = Pattern.compile("o_[a-z0-9_]{3,16}\\.json");
    private volatile Path cachedDirPath;
    private static final Pattern TEMP_FILE_PATTERN = Pattern.compile("o_[a-z0-9_]{3,16}\\.json\\.tmp");
    private final Random random;

    private static int countProfileFiles(Path path) throws IOException {
        int linksNofollow = 0;
        try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path);){
            for (Path resolve : directoryStream) {
                if (!PLAYER_FILE_PATTERN.matcher(resolve.getFileName().toString()).matches() || !Files.isRegularFile(resolve, LinkOption.NOFOLLOW_LINKS)) continue;
                ++linksNofollow;
            }
        }
        return linksNofollow;
    }

    private String formatEntryState(Entry entry) {
        if (entry.min2.isFlag()) {
            return "L";
        }
        return entry.value == 1 ? "P" : "-";
    }

    public void setPersistenceEnabled(boolean persistFilesFlag) {
        boolean persistenceEnabled2 = this.persistenceEnabled;
        this.persistenceEnabled = persistFilesFlag;
        if (persistFilesFlag && !persistenceEnabled2) {
            for (Entry entry : new ArrayList<Entry>(this.entriesByName.values())) {
                this.scheduleLoad(entry);
            }
        }
    }

    private void loadProfileFromDisk(Entry entry, String linksText) {
        HabitsRecordData habitsRecordData = null;
        try {
            if (!DirExtractionUtils.isFlag()) {
                String smallUtf8File;
                Path pathDir = this.getProfileDir();
                Path resolve = pathDir.resolve(linksText + JSON_EXTENSION);
                if (Files.isRegularFile(resolve, LinkOption.NOFOLLOW_LINKS) && Files.size(resolve) <= 16384L && (smallUtf8File = OpponentProfileStore.readSmallUtf8File(resolve)) != null) {
                    habitsRecordData = HabitsRecordJsonCodec.parseHabitsRecord(smallUtf8File);
                }
                if (Files.isDirectory(pathDir, new LinkOption[0])) {
                    this.off = OpponentProfileStore.countProfileFiles(pathDir);
                }
            }
        } catch (IOException | RuntimeException e2) {
            OpponentProfileStore.reportIoError("load", e2);
        }
        this.load.add(new Loaded(entry, habitsRecordData));
    }

    public static String toProfileKey(String compileRootText) {
        if (compileRootText == null) {
            return null;
        }
        String lowerCase = compileRootText.toLowerCase(Locale.ROOT);
        return USERNAME_PATTERN.matcher(lowerCase).matches() ? "o_" + lowerCase : null;
    }

    private void saveEntryIfDue(Entry entry, boolean persistFilesFlag) {
        MinVec min2 = entry.min2;
        if (this.persistenceEnabled && min2.getText() != null && min2.isUidActive() && !DirExtractionUtils.isFlag()) {
            if (entry.value != 2) {
                this.scheduleLoad(entry);
            } else {
                String formatArms;
                long longValue = this.clockMs.getAsLong();
                if ((persistFilesFlag || entry.longValue == Long.MIN_VALUE || longValue < entry.longValue || longValue - entry.longValue >= 30000L) && (formatArms = HabitsRecordJsonCodec.serializeHabitsRecordWithinLimit(min2.getUidMin(longValue))) != null) {
                    entry.longValue = longValue;
                    boolean pruneExistingFlag = !this.hasSavedOnce;
                    this.hasSavedOnce = true;
                    String persistFilesText = min2.getText();
                    this.trySubmit(() -> this.writeProfileFile(entry, persistFilesText, formatArms, pruneExistingFlag));
                }
            }
        }
    }

    private static long getLastModifiedMs(Path path) throws IOException {
        return Files.getLastModifiedTime(path, LinkOption.NOFOLLOW_LINKS).toMillis();
    }

    public String describeState() {
        Path path;
        StringBuilder stringBuilder = new StringBuilder("dir=");
        try {
            path = this.getProfileDir();
        } catch (RuntimeException e) {
            path = null;
        }
        stringBuilder.append(path == null ? "?" : path.toString());
        stringBuilder.append(" persist=").append(this.persistenceEnabled ? "on" : "off");
        int off = this.off;
        stringBuilder.append(" files=").append(off < 0 ? "?" : String.valueOf(off));
        ArrayList<Entry> arrayList = new ArrayList<Entry>(this.entriesByName.values());
        Collections.reverse(arrayList);
        int persistFilesCounter = 0;
        for (Entry entry : arrayList) {
            if (persistFilesCounter++ >= 16) break;
            stringBuilder.append(' ').append(entry.min2.getText() == null ? "mem" : entry.min2.getText()).append(':').append(entry.min2.getMin()).append(':').append(this.formatEntryState(entry));
        }
        return stringBuilder.toString();
    }

    private void scheduleLoad(Entry entry) {
        String persistFilesText = entry.min2.getText();
        if (entry.value == 0 && persistFilesText != null && this.persistenceEnabled && !DirExtractionUtils.isFlag()) {
            entry.value = 1;
            if (!this.trySubmit(() -> this.loadProfileFromDisk(entry, persistFilesText))) {
                entry.value = 0;
            }
        }
    }

    public void forgetProfile(String persistFilesText) {
        this.entriesByName.remove(OpponentProfileStore.toLowerKey(persistFilesText));
        String profileKey = OpponentProfileStore.toProfileKey(persistFilesText);
        if (profileKey != null && this.persistenceEnabled && !DirExtractionUtils.isFlag()) {
            this.trySubmit(() -> this.deleteProfileFiles(profileKey));
        }
    }

    private static String toLowerKey(String lowerCaseText) {
        return lowerCaseText == null ? "" : lowerCaseText.toLowerCase(Locale.ROOT);
    }

    public static OpponentProfileStore createDefault() {
        return new OpponentProfileStore(OpponentProfileStore::getDefaultProfileDir, new LazyDaemon(), System::currentTimeMillis, new Random());
    }

    private void deleteProfileFiles(String forgetCompileText) {
        if (!DirExtractionUtils.isFlag() && PROFILE_KEY_PATTERN.matcher(forgetCompileText).matches()) {
            try {
                Path pathDir = this.getProfileDir();
                Files.deleteIfExists(pathDir.resolve(forgetCompileText + JSON_EXTENSION));
                Files.deleteIfExists(pathDir.resolve(forgetCompileText + TEMP_FILE_SUFFIX));
                if (Files.isDirectory(pathDir, new LinkOption[0])) {
                    this.off = OpponentProfileStore.countProfileFiles(pathDir);
                }
            } catch (IOException | RuntimeException e) {
                OpponentProfileStore.reportIoError("forget", e);
            }
        }
    }

    public String describeProfile(MinVec minVec) {
        String memPersistText;
        if (minVec == null) {
            return "-";
        }
        Entry filespersistmap = this.entriesByName.get(OpponentProfileStore.toLowerKey(minVec.getUidText()));
        memPersistText = !this.persistenceEnabled ? "off" : (minVec.getText() == null ? "mem" : minVec.getText());
        String memPersistText2 = filespersistmap != null && filespersistmap.min2 == minVec ? this.formatEntryState(filespersistmap) : (minVec.isFlag() ? "L" : "-");
        return memPersistText + ":" + minVec.getMin() + ":" + memPersistText2;
    }

    private void evictOldEntries() {
        Iterator<Entry> iterator = this.entriesByName.values().iterator();
        while (this.entriesByName.size() > 64 && iterator.hasNext()) {
            Entry entry = iterator.next();
            iterator.remove();
            if (!entry.min2.isUidActive()) continue;
            this.saveEntryIfDue(entry, true);
        }
    }

    public void applyLoadedProfiles() {
        Entry poll2;
        Loaded loaded;
        while ((loaded = this.load.poll()) != null) {
            Entry entry = loaded.entry();
            entry.value = 2;
            HabitsRecordData record = loaded.record();
            if (record == null || !OpponentProfileStore.uuidMatchesText(entry.min2.getUUID(), record.name())) continue;
            entry.min2.handleMinArms(record);
        }
        while ((poll2 = this.retryQueue.poll()) != null) {
            poll2.longValue = Long.MIN_VALUE;
            poll2.min2.updateFlag();
        }
    }

    private static String readSmallUtf8File(Path path) throws IOException {
        String formatUtf;
        try (InputStream inputStream = Files.newInputStream(path, new OpenOption[0]);){
            byte[] nBytes = inputStream.readNBytes(16385);
            if (nBytes.length > 16384) {
                String string = null;
                return string;
            }
            formatUtf = new String(nBytes, StandardCharsets.UTF_8);
        }
        return formatUtf;
    }

    public boolean isPersistenceEnabled() {
        return this.persistenceEnabled;
    }

    private static Path getDefaultProfileDir() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve("kothengine").resolve("bots").resolve("opponents");
        } catch (Throwable e) {
            return Path.of(System.getProperty("user.dir"), "config", "kothengine", "bots", "opponents");
        }
    }

    private static boolean uuidMatchesText(UUID uuid, String dirJsonText) {
        return uuid != null && dirJsonText != null && uuid.toString().equalsIgnoreCase(dirJsonText);
    }

    public void saveAllEntries() {
        for (Entry entry : new ArrayList<Entry>(this.entriesByName.values())) {
            if (!entry.min2.isUidActive()) continue;
            this.saveEntryIfDue(entry, true);
        }
    }

    private void writeProfileFile(Entry entry, String pruneExistingText, String formatArms, boolean pruneExistingFlag) {
        byte[] bytes;
        if (!DirExtractionUtils.isFlag() && PROFILE_KEY_PATTERN.matcher(pruneExistingText).matches() && (bytes = formatArms.getBytes(StandardCharsets.UTF_8)).length <= 16384) {
            Path profileDir2;
            Path path = null;
            try {
                profileDir2 = this.getProfileDir();
                Files.createDirectories(profileDir2, new FileAttribute[0]);
                Path resolve = profileDir2.resolve(pruneExistingText + JSON_EXTENSION);
                path = profileDir2.resolve(pruneExistingText + TEMP_FILE_SUFFIX);
                Files.write(path, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                if (DirExtractionUtils.isFlag()) {
                    Files.deleteIfExists(path);
                    return;
                }
                try {
                    Files.move(path, resolve, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(path, resolve, StandardCopyOption.REPLACE_EXISTING);
                }
                path = null;
            } catch (IOException | RuntimeException e2) {
                OpponentProfileStore.reportIoError("save", e2);
                if (path != null) {
                    OpponentProfileStore.deleteQuietly(path);
                }
                this.retryQueue.add(entry);
                return;
            }
            try {
                int off = OpponentProfileStore.countProfileFiles(profileDir2);
                if (pruneExistingFlag || off > 200) {
                    this.pruneOldProfiles(profileDir2, pruneExistingText);
                    off = OpponentProfileStore.countProfileFiles(profileDir2);
                }
                this.off = off;
            } catch (Exception e3) {
                OpponentProfileStore.reportIoError("prune", e3);
            }
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException | RuntimeException e) {
            OpponentProfileStore.reportIoError("cleanup", e);
        }
    }

    public MinVec getOrCreateProfile(String persistFilesText, UUID uUID) {
        String lowerCase = OpponentProfileStore.toLowerKey(persistFilesText);
        Entry filespersistmap = this.entriesByName.get(lowerCase);
        if (filespersistmap != null && uUID != null && !uUID.equals(filespersistmap.min2.getUUID())) {
            this.entriesByName.remove(lowerCase);
            filespersistmap = null;
        }
        if (filespersistmap == null) {
            filespersistmap = new Entry(new MinVec(persistFilesText, uUID, this.random));
            this.entriesByName.put(lowerCase, filespersistmap);
            this.evictOldEntries();
        }
        if (this.persistenceEnabled) {
            this.scheduleLoad(filespersistmap);
        }
        return filespersistmap.min2;
    }

    private static void reportIoError(String dirJsonText, Throwable throwable) {
    }

    private Path getProfileDir() {
        Path path = this.cachedDirPath;
        if (path == null) {
            this.cachedDirPath = path = this.dir.get();
        }
        return path;
    }

    public void saveProfile(MinVec minVec, boolean persistFilesFlag) {
        Entry filespersistmap;
        if (minVec != null && (filespersistmap = this.entriesByName.get(OpponentProfileStore.toLowerKey(minVec.getUidText()))) != null && filespersistmap.min2 == minVec) {
            this.saveEntryIfDue(filespersistmap, persistFilesFlag);
        }
    }

    private boolean trySubmit(Runnable runnable) {
        try {
            this.io.execute(runnable);
            return true;
        } catch (RejectedExecutionException e) {
            OpponentProfileStore.reportIoError("submit", e);
            return false;
        }
    }

    private void pruneOldProfiles(Path path, String compileLinksText) throws IOException {
        long asLong = this.clockMs.getAsLong();
        ArrayList<Aged> arrayList = new ArrayList<Aged>();
        try (DirectoryStream<Path> directoryStream = Files.newDirectoryStream(path);){
            for (Path resolve : directoryStream) {
                String compileCommandText = resolve.getFileName().toString();
                if (!Files.isRegularFile(resolve, LinkOption.NOFOLLOW_LINKS)) continue;
                if (PLAYER_FILE_PATTERN.matcher(compileCommandText).matches()) {
                    if (compileCommandText.equals(compileLinksText + JSON_EXTENSION)) continue;
                    arrayList.add(new Aged(resolve, OpponentProfileStore.getLastModifiedMs(resolve), compileCommandText));
                    continue;
                }
                if (!TEMP_FILE_PATTERN.matcher(compileCommandText).matches() || compileCommandText.equals(compileLinksText + TEMP_FILE_SUFFIX) || asLong - OpponentProfileStore.getLastModifiedMs(resolve) <= 60000L) continue;
                Files.deleteIfExists(resolve);
            }
        }
        int compileLinksLimit = arrayList.size() + 1 - 200;
        if (compileLinksLimit > 0) {
            arrayList.sort(Comparator.comparingLong(Aged::modified).thenComparing(Aged::name));
            for (int i = 0; i < compileLinksLimit && i < arrayList.size(); ++i) {
                Files.deleteIfExists(((Aged)arrayList.get(i)).path());
            }
        }
    }

    public OpponentProfileStore(Supplier<Path> supplier, Executor executor, LongSupplier longSupplier, Random random) {
        this.load = new ConcurrentLinkedQueue();
        this.retryQueue = new ConcurrentLinkedQueue();
        this.dir = Objects.requireNonNull(supplier, "dir");
        this.io = Objects.requireNonNull(executor, "io");
        this.clockMs = Objects.requireNonNull(longSupplier, "clockMs");
        this.random = random == null ? new Random() : random;
    }

    private static final class Entry {
        long longValue = Long.MIN_VALUE;
        int value = 0;
        final MinVec min2;

        Entry(MinVec min) {
            this.min2 = min;
        }
    }

    private record Loaded(Entry entry, HabitsRecordData record) {
    }

    private static final class LazyDaemon
    implements Executor {
        private ThreadPoolExecutor threadPoolExecutor;

        private LazyDaemon() {
        }

        @Override
        public synchronized void execute(Runnable runnable) {
            if (this.threadPoolExecutor == null) {
                ThreadPoolExecutor threadPoolExecutor = new ThreadPoolExecutor(1, 1, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), LazyDaemon::newWorkerThread);
                threadPoolExecutor.allowCoreThreadTimeOut(true);
                this.threadPoolExecutor = threadPoolExecutor;
            }
            this.threadPoolExecutor.execute(runnable);
        }

        private static Thread newWorkerThread(Runnable runnable) {
            Thread thread = new Thread(runnable, OpponentProfileStore.WORKER_THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        }
    }

    private record Aged(Path path, long modified, String name) {
    }
}

