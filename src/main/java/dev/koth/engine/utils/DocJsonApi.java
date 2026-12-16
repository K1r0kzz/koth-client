package dev.koth.engine.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public interface DocJsonApi {
   DocJsonApi.Result<DocJsonApi.Membership> getPropertyMismatch(String var1, String var2, String var3, String var4);

   DocJsonApi.Result<DocJsonApi.Snapshot> getRetainedMessages(
      String var1, String var2, JsonObject var3, JsonArray var4, long var5, JsonObject var7, long var8, long var10
   );

   void handleMemberPost(String var1, String var2);

   public static final class Membership {
      public final String offlineText;
      public final String membershipText;
      public final String offlineVersionJsonText;
      public final String offlineVersionText;

      public Membership(String offlineText, String text, String text2, String text3) {
         this.offlineText = offlineText;
         this.membershipText = text;
         this.offlineVersionJsonText = text2;
         this.offlineVersionText = text3;
      }
   }

   public static final class Result<T> {
      public final T offlineObject;
      public final String closedOfflineText;
      public final boolean offlineFlag;

      public static <T> DocJsonApi.Result<T> failure(String docJsonText) {
         return new DocJsonApi.Result<>(false, null, docJsonText);
      }

      private Result(boolean offlineFlag, T t, String closedOfflineText) {
         this.offlineFlag = offlineFlag;
         this.offlineObject = t;
         this.closedOfflineText = closedOfflineText;
      }

      public static <T> DocJsonApi.Result<T> success(T t) {
         return new DocJsonApi.Result<>(true, t, null);
      }
   }

   public static final class Snapshot {
      public final JsonArray jsonArray;
      public final boolean versionJsonActive;
      public final long versionTime;
      public final String versionText;
      public final JsonObject jsonObject;
      public final long snapshotTime;
      public final JsonArray jsonArray2VersionJson;
      public final String versionJsonText;

      public Snapshot(
         String text, String versionText, boolean flag, long versionTime, JsonArray jsonArray, JsonObject jsonObject, JsonArray jsonArray2, long time
      ) {
         this.versionJsonText = text;
         this.versionText = versionText;
         this.versionJsonActive = flag;
         this.versionTime = versionTime;
         this.jsonArray = jsonArray;
         this.jsonObject = jsonObject;
         this.jsonArray2VersionJson = jsonArray2;
         this.snapshotTime = time;
      }
   }
}
