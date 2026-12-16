package dev.koth.combatengine.client.config;

import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class ProfileIo implements AutoCloseable {
   private final ProfileService profiles;
   private final ExecutorService executor;
   private volatile Thread ioThread;

   public ProfileIo(ProfileService profiles) {
      this.profiles = Objects.requireNonNull(profiles, "profiles");
      this.executor = Executors.newSingleThreadExecutor(this::createThread);
   }

   private Thread createThread(Runnable task) {
      Thread thread = Thread.ofPlatform().name("KOTH-Config-IO").daemon(true).unstarted(task);
      this.ioThread = thread;
      return thread;
   }

   public boolean isAvailable() {
      try {
         return Boolean.TRUE.equals(this.call(this.profiles::isAvailable));
      } catch (UnsatisfiedLinkError var2) {
         return false;
      }
   }

   public JsonObject listProfiles() {
      return this.call(this.profiles::listProfiles);
   }

   public JsonObject getProfile(String id) {
      return this.call(() -> this.profiles.getProfile(id));
   }

   public JsonObject saveProfile(ProfileStore.SaveRequest request) {
      return this.call(() -> this.profiles.saveProfile(request));
   }

   public JsonObject selectProfile(String id) {
      return this.call(() -> this.profiles.selectProfile(id));
   }

   public JsonObject deleteProfile(String id) {
      return this.call(() -> this.profiles.deleteProfile(id));
   }

   public CompletableFuture<JsonObject> listProfilesAsync() {
      return CompletableFuture.supplyAsync(this::listProfiles, this.executor);
   }

   public void execute(Runnable operation) {
      this.executor.execute(operation);
   }

   public <T> CompletableFuture<T> submit(Supplier<T> operation) {
      return CompletableFuture.supplyAsync(operation, this.executor);
   }

   private <T> T call(Supplier<T> operation) {
      if (Thread.currentThread() == this.ioThread) {
         return operation.get();
      } else {
         try {
            return this.executor.submit(operation::get).get();
         } catch (InterruptedException var5) {
            Thread.currentThread().interrupt();
            return null;
         } catch (ExecutionException var6) {
            if (var6.getCause() instanceof UnsatisfiedLinkError error) {
               throw error;
            } else {
               var6.printStackTrace();
               return null;
            }
         }
      }
   }

   @Override
   public void close() {
      this.executor.shutdown();

      try {
         this.executor.awaitTermination(2L, TimeUnit.SECONDS);
      } catch (InterruptedException var2) {
         Thread.currentThread().interrupt();
      }
   }
}
