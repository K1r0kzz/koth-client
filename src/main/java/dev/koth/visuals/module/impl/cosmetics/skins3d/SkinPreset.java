package dev.koth.visuals.module.impl.cosmetics.skins3d;

import dev.koth.visuals.KothBase;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.AssetInfo.TextureAssetInfo;
import dev.koth.visuals.annotations.Nullable;

public enum SkinPreset {
   OWN("own", "Your skin", "Yours", "Your own skin, with its outer layer in real 3D", false, 1.0F, SkinPreset.Proportions.PLAIN, -4222985),
   EGIRL(
      "egirl",
      "E-Girl",
      "Original",
      "Split-dye hair down her back, a choker and platform boots",
      true,
      0.95F,
      new SkinPreset.Proportions(1.0F, 0.92F, 0.92F, 0.9F, 0.9F),
      -546605
   ),
   STARGAZER(
      "stargazer",
      "Stargazer",
      "Original",
      "A hooded mage, stars stitched into the cloak, eyes that glow",
      false,
      1.04F,
      new SkinPreset.Proportions(1.0F, 1.07F, 1.08F, 1.02F, 1.02F),
      -3561473
   ),
   SHINOBI(
      "shinobi",
      "Shinobi",
      "Original",
      "Hood and mask, a headband in the wind, a sword across the back",
      false,
      1.0F,
      new SkinPreset.Proportions(0.98F, 0.95F, 0.94F, 0.95F, 0.95F),
      -4883457
   ),
   PETER_GRIFFIN(
      "peter_griffin",
      "Peter Griffin",
      "Icon",
      "A round belly, wire glasses, a cleft chin and rolled-up sleeves",
      false,
      1.0F,
      SkinPreset.Proportions.PLAIN,
      -9262216,
      true
   ),
   SPIDERMAN(
      "spiderman",
      "Spider-Man",
      "Icon",
      "Tom Holland's Homecoming suit, a detailed face and a removable cloth mask",
      false,
      0.96F,
      SkinPreset.Proportions.PLAIN,
      -2806984,
      true
   ),
   MARIO(
      "mario", "Mario", "Icon", "Tiny voxels, a round nose, a scalloped moustache and stitched blue overalls", false, 0.84F, SkinPreset.Proportions.PLAIN, -1235664, true
   ),
   PIKACHU("pikachu", "Pikachu", "Icon", "Black-tipped ears, red cheek pouches and a solid lightning-bolt tail", false, 0.5F, SkinPreset.Proportions.PLAIN, -403385, true),
   SPONGEBOB(
      "spongebob", "SpongeBob", "Icon", "A tiny-voxel sponge, bright blue eyes, a big smile and square pants", true, 0.76F, SkinPreset.Proportions.PLAIN, -6837, true
   ),
   UWU_GIRL(
      "uwu_girl",
      "E-Girl 2",
      "Icon",
      "The UwU Girl: wavy brown hair, a pink cat headset and a soft grey hoodie",
      true,
      0.96F,
      SkinPreset.Proportions.PLAIN,
      -1261359,
      true
   );

   static final Identifier SPIDER_FACE_TEXTURE = KothBase.id("textures/skins3d/spiderman_unmasked.png");
   static final Identifier SPIDER_FACE_MODEL = KothBase.id("models/skins3d/spiderman_unmasked.vxm");
   static final Identifier SPIDER_SHELL_MODEL = KothBase.id("models/skins3d/spiderman_mask_shell.vxm");
   static final Identifier SPIDER_DROP_MODEL = KothBase.id("models/skins3d/spiderman_mask_dropped.vxm");
   public final String key;
   public final String label;
   public final String family;
   public final String description;
   public final boolean slim;
   public final float height;
   public final SkinPreset.Proportions build;
   public final int accent;
   @Nullable
   private final Identifier texture;
   @Nullable
   private final Identifier voxelModel;
   @Nullable
   private SkinTextures lastIn;
   @Nullable
   private SkinTextures lastOut;

   private SkinPreset(String text, String label, String family, String description, boolean slim, float height, SkinPreset.Proportions proportions, int accent) {
      this(text, label, family, description, slim, height, proportions, accent, false);
   }

   private SkinPreset(String text, String label, String family, String description, boolean slim, float height, SkinPreset.Proportions build, int accent, boolean voxel) {
      this.key = text;
      this.label = label;
      this.family = family;
      this.description = description;
      this.slim = slim;
      this.height = height;
      this.build = build;
      this.accent = accent;
      this.texture = text.equals("own") ? null : KothBase.id("textures/skins3d/" + text + ".png");
      this.voxelModel = voxel ? KothBase.id("models/skins3d/" + text + ".vxm") : null;
   }

   @Nullable
   public Identifier texture() {
      return this == SPIDERMAN && SpiderMask.unmasked() ? SPIDER_FACE_TEXTURE : this.texture;
   }

   @Nullable
   public Identifier voxelModel() {
      return this == SPIDERMAN && SpiderMask.unmasked() ? SPIDER_FACE_MODEL : this.voxelModel;
   }

   @Nullable
   public static Identifier voxelModel(Identifier texturePath) {
      if (texturePath.equals(SPIDER_FACE_TEXTURE)) {
         return SPIDER_FACE_MODEL;
      } else {
         for (SkinPreset skinPreset : values()) {
            if (texturePath.equals(skinPreset.texture)) {
               return skinPreset.voxelModel;
            }
         }

         return null;
      }
   }

   @Nullable
   public static SkinPreset sculpted(Identifier texturePath) {
      if (texturePath.equals(SPIDER_FACE_TEXTURE)) {
         return SPIDERMAN;
      } else {
         for (SkinPreset sculpted : values()) {
            if (sculpted.voxelModel != null && texturePath.equals(sculpted.texture)) {
               return sculpted;
            }
         }

         return null;
      }
   }

   static boolean spiderTexture(Identifier texturePath) {
      return texturePath.equals(SPIDERMAN.texture) || texturePath.equals(SPIDER_FACE_TEXTURE);
   }

   public SkinTextures dress(SkinTextures lastIn) {
      Identifier id = this.texture();
      if (id == null) {
         return lastIn;
      } else {
         if (lastIn != this.lastIn || this.lastOut == null || !this.lastOut.body().texturePath().equals(id)) {
            TextureAssetInfo textureAssetInfo = new TextureAssetInfo(KothBase.id("skins3d/" + this.key + (id.equals(SPIDER_FACE_TEXTURE) ? "_unmasked" : "")), id);
            this.lastOut = new SkinTextures(textureAssetInfo, lastIn.cape(), lastIn.elytra(), this.slim ? PlayerSkinType.SLIM : PlayerSkinType.WIDE, lastIn.secure());
            this.lastIn = lastIn;
         }

         return this.lastOut;
      }
   }

   public static String[] labels() {
      SkinPreset[] skinPresets = values();
      String[] texts = new String[skinPresets.length];

      for (int i = 0; i < skinPresets.length; i++) {
         texts[i] = skinPresets[i].label;
      }

      return texts;
   }

   public static SkinPreset byLabel(String text) {
      for (SkinPreset byLabel : values()) {
         if (byLabel.label.equals(text)) {
            return byLabel;
         }
      }

      return OWN;
   }

   @Nullable
   public static SkinPreset byKey(String text) {
      for (SkinPreset byKey : values()) {
         if (byKey.key.equalsIgnoreCase(text) || byKey.label.equalsIgnoreCase(text)) {
            return byKey;
         }
      }

      return null;
   }

   public record Proportions(float headWidth, float headHeight, float headDepth, float bodyWidth, float bodyDepth, float legWidth, float legDepth) {
      public static final SkinPreset.Proportions PLAIN = new SkinPreset.Proportions(1.0F, 1.0F, 1.0F, 1.0F, 1.0F);

      public Proportions(float amount, float bodyDepthValue, float limbWidth, float otherAmount, float legLength) {
         this(amount, amount, amount, bodyDepthValue, limbWidth, otherAmount, legLength);
      }

      public float scale(float amount) {
         return amount * 32.0F / (24.0F + 8.0F * this.headHeight);
      }
   }
}
