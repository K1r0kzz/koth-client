package dev.koth.engine.utils;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class SusOwnRegionStorage {
   private static final Logger LOGGER = LoggerFactory.getLogger(SusOwnRegionStorage.class);
   private static final long SAVE_INTERVAL_MS = 30000L;
   private Path file;
   private boolean attemptedLoad;
   private long lastAttempt;
   private long savedRevision;
   private String savedData;

   void load(SusAutomaticOwnRegions regions, long now) {
      if (!this.attemptedLoad) {
         this.attemptedLoad = true;
         this.lastAttempt = now;
         Path path = FabricLoader.getInstance().getConfigDir().resolve("kothengine").resolve("sus-own-regions.txt");

         try {
            try {
               this.savedData = Files.readString(path);
            } catch (NoSuchFileException var6) {
               this.savedData = "";
            }

            regions.restore(this.savedData, now);
            this.savedRevision = regions.revision();
            this.file = path;
         } catch (RuntimeException | IOException var7) {
            LOGGER.warn("Could not load Sus own regions from {}", path, var7);
         }
      }
   }

   void save(SusAutomaticOwnRegions regions, long now, boolean flush) {
      if (this.file != null && regions.revision() != this.savedRevision && (flush || now - this.lastAttempt >= 30000L)) {
         this.lastAttempt = now;

         try {
            String data = regions.snapshot(now);
            if (!data.equals(this.savedData)) {
               writeSnapshot(this.file, data);
            }

            this.savedData = data;
            this.savedRevision = regions.revision();
         } catch (RuntimeException | IOException var6) {
            LOGGER.warn("Could not save Sus own regions to {}", this.file, var6);
         }
      }
   }

   static void writeSnapshot(Path path, String data) throws IOException {
      Files.createDirectories(path.getParent());
      Path temporary = Files.createTempFile(path.getParent(), "sus-own-regions-", ".tmp");

      try {
         Files.writeString(temporary, data);

         try {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var7) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(temporary);
      }
   }
}
