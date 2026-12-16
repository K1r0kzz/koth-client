package dev.koth.engine.utils;

public enum Clue {
   BLOCKS(Sense.STRUCTURE, 0, 100, 0L, "Base", true),
   TRADING_HALL(Sense.LIFE, 4, 6, 3600000L, "Trading hall", false),
   IRON_FARM(Sense.LIFE, 5, 5, 3600000L, "Iron farm", false),
   TRADED_VILLAGER(Sense.LIFE, 2, 6, 3600000L, "Traded villagers", false),
   PET(Sense.LIFE, 3, 6, 3600000L, "Pets", false),
   NAMED_MOB(Sense.LIFE, 2, 4, 3600000L, "Named mobs", false),
   LEASHED(Sense.LIFE, 1, 3, 3600000L, "Leashed mobs", false),
   ITEM_FRAME(Sense.LIFE, 2, 6, 3600000L, "Item frames", false),
   ARMOR_STAND(Sense.LIFE, 2, 4, 3600000L, "Armor stands", false),
   STORAGE_CART(Sense.LIFE, 2, 4, 3600000L, "Storage carts", false),
   ANIMAL_PEN(Sense.LIFE, 3, 3, 3600000L, "Animal pens", false),
   CHEST_USE(Sense.ACTIVITY, 4, 8, 900000L, "Chests opened", false),
   MACHINE(Sense.ACTIVITY, 1, 4, 900000L, "Machines running", false),
   WORKSTATION(Sense.ACTIVITY, 2, 4, 900000L, "Crafting", false),
   MINING(Sense.ACTIVITY, 1, 2, 900000L, "Mining", false),
   BUILDING(Sense.ACTIVITY, 1, 2, 900000L, "Building", false),
   SPAWNER(Sense.ACTIVITY, 3, 6, 900000L, "Active spawner", false),
   DOORS(Sense.ACTIVITY, 1, 3, 900000L, "Doors and levers", false),
   LOGOUT(Sense.PRESENCE, 6, 10, 7200000L, "Logged out here", false),
   LOGIN(Sense.PRESENCE, 4, 8, 7200000L, "Logged in here", false),
   HIDDEN_PLAYER(Sense.PRESENCE, 2, 4, 600000L, "Hidden player", false),
   REMEMBERED(Sense.STRUCTURE, 0, 100, 0L, "Found before", true),
   STORAGE_OPENED(Sense.ACTIVITY, 4, 8, 3600000L, "Chest opened", false),
   STORAGE_DOUBLE(Sense.ACTIVITY, 64, 64, 0L, "Double chest opened", true),
   STORAGE_SHULKER(Sense.ACTIVITY, 62, 62, 0L, "Shulker box used again", true),
   STORAGE_REUSED(Sense.ACTIVITY, 58, 58, 0L, "Chest used again", true),
   MACHINE_PROOF(Sense.ACTIVITY, 56, 56, 0L, "Machine running", true),
   SPAWNER_PROOF(Sense.ACTIVITY, 56, 56, 0L, "Spawner in use", true),
   TRADING_HALL_PROOF(Sense.LIFE, 58, 62, 0L, "Trading hall", true),
   PEARL_STASIS(Sense.LIFE, 58, 64, 0L, "Pearl stasis", true),
   AQUARIUM(Sense.LIFE, 2, 6, 3600000L, "Aquarium", false),
   PLAYER_MADE_CREATURE(Sense.LIFE, 6, 6, 3600000L, "Player made creature", false),
   VILLAGER_CURING(Sense.LIFE, 7, 7, 3600000L, "Villager being cured", false),
   PLAYER_MADE_GROUP(Sense.LIFE, 56, 56, 0L, "Player made creatures", true),
   DECOR(Sense.LIFE, 4, 6, 3600000L, "Decor", false),
   DECORATED_ROOM(Sense.LIFE, 60, 66, 0L, "Decorated room", true),
   PLAYER_DWELL(Sense.PRESENCE, 5, 5, 7200000L, "Player stays deep here", false),
   REPEATED_VISIT(Sense.PRESENCE, 8, 8, 7200000L, "Players keep coming here", false),
   SMALL_STASH(Sense.STRUCTURE, 4, 4, 3600000L, "Small stash", false);

   public final String clueJoinText;
   public final boolean clueHostActive;
   public final long cooldownMs;
   public final Sense sense;
   public final int clueWeight;
   public final int clueJoinValue;

   public boolean isTime() {
      return this.cooldownMs > 0L;
   }

   private Clue(Sense sense, int value, int value2, long time, String text, boolean flag) {
      this.sense = sense;
      this.clueWeight = value;
      this.clueJoinValue = value2;
      this.cooldownMs = time;
      this.clueJoinText = text;
      this.clueHostActive = flag;
   }
}
