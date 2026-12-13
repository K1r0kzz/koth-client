package dev.koth.ui.preview;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.entity.state.VillagerEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import net.minecraft.village.VillagerData;
import net.minecraft.village.VillagerProfession;
import net.minecraft.village.VillagerType;

/**
 * The bots' own characters on the preview stage: the bot skins that ship with the module engine, each with its tool
 * in hand (the miner's pickaxe, the builder's scaffolding, the pilot's rockets and elytra...). The trade bot is a
 * librarian villager. Bots without a character of their own keep the skin you picked and only get their item.
 */
public final class BotAvatar {
    private record Look(String skin, ItemStack main, ItemStack chest, boolean villager) {}

    private static final Map<String, SkinTextures> SKINS = new HashMap<>();
    private static VillagerEntityRenderState villager;

    private BotAvatar() {}

    private static Look look(PreviewScene.Spec spec) {
        BotPreview.Bot bot = BotPreview.of(spec);
        if (bot == null) return null;
        return switch (bot) {
            case MINER -> new Look("min02", new ItemStack(Items.NETHERITE_PICKAXE), ItemStack.EMPTY, false);
            case BUILDER -> new Look("bld01", new ItemStack(Items.SCAFFOLDING), ItemStack.EMPTY, false);
            case PILOT -> new Look("plt09", new ItemStack(Items.FIREWORK_ROCKET), new ItemStack(Items.ELYTRA), false);
            case RTP -> new Look("rtp07", new ItemStack(Items.RECOVERY_COMPASS), ItemStack.EMPTY, false);
            case TPA -> new Look("tpa08", new ItemStack(Items.ENDER_PEARL), ItemStack.EMPTY, false);
            case VILLAGER -> new Look(null, ItemStack.EMPTY, ItemStack.EMPTY, true);
            case FINDER -> new Look(null, new ItemStack(Items.FIREWORK_ROCKET), new ItemStack(Items.ELYTRA), false);
            case AUCTION -> new Look(null, new ItemStack(Items.BUNDLE), ItemStack.EMPTY, false);
            case SPAWNER -> new Look(null, new ItemStack(Items.SPAWNER), ItemStack.EMPTY, false);
        };
    }

    /** True when the bot brings its own character, so the skin picker has nothing to change. */
    public static boolean ownCharacter(PreviewScene.Spec spec) {
        Look look = look(spec);
        return look != null && (look.skin() != null || look.villager());
    }

    /** Dresses the preview player as the bot; the trade bot comes back as a villager instead. */
    public static LivingEntityRenderState dress(PreviewScene.Spec spec, PlayerEntityRenderState state) {
        Look look = look(spec);
        if (look == null) return state;
        try {
            if (look.villager()) return villager(state);
            if (look.skin() != null) {
                SkinTextures skin = skin(look.skin());
                if (skin != null) {
                    state.skinTextures = skin;
                    state.capeVisible = false;
                    state.hatVisible = state.jacketVisible = state.leftSleeveVisible = state.rightSleeveVisible = true;
                    state.leftPantsLegVisible = state.rightPantsLegVisible = true;
                }
                state.equippedHeadStack = ItemStack.EMPTY;
                state.equippedLegsStack = ItemStack.EMPTY;
                state.equippedFeetStack = ItemStack.EMPTY;
                state.headItemRenderState.clear();
            }
            state.equippedChestStack = look.chest();
            hold(state, look.main());
        } catch (RuntimeException | LinkageError error) {
            // Show the plain preview player rather than nothing.
        }
        return state;
    }

    private static void hold(PlayerEntityRenderState state, ItemStack stack) {
        var client = MinecraftClient.getInstance();
        state.rightHandItem = stack;
        state.leftHandItem = ItemStack.EMPTY;
        state.leftHandItemState.clear();
        state.rightHandItemState.clear();
        if (!stack.isEmpty()) {
            client.getItemModelManager().clearAndUpdate(state.rightHandItemState, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                client.world, client.player, 0);
        }
        state.rightArmPose = stack.isEmpty() ? BipedEntityModel.ArmPose.EMPTY : BipedEntityModel.ArmPose.ITEM;
        state.leftArmPose = BipedEntityModel.ArmPose.EMPTY;
    }

    private static LivingEntityRenderState villager(PlayerEntityRenderState from) {
        if (villager == null) {
            villager = new VillagerEntityRenderState();
            villager.entityType = EntityType.VILLAGER;
            villager.villagerData = new VillagerData(Registries.VILLAGER_TYPE.getOrThrow(VillagerType.PLAINS),
                Registries.VILLAGER_PROFESSION.getOrThrow(VillagerProfession.LIBRARIAN), 3);
        }
        villager.width = .6f;
        villager.height = 1.95f;
        villager.baseScale = 1f;
        villager.age = from.age;
        villager.light = from.light;
        villager.hurt = from.hurt;
        villager.limbSwingAnimationProgress = from.limbSwingAnimationProgress;
        villager.limbSwingAmplitude = from.limbSwingAmplitude;
        villager.headRolling = false;
        villager.baby = false;
        villager.invisible = false;
        villager.displayName = null;
        return villager;
    }

    /** The engine's bot skin, with its eye and core layers painted on when it has them. */
    private static SkinTextures skin(String code) {
        if (SKINS.containsKey(code)) return SKINS.get(code);
        SkinTextures skin = null;
        try {
            var client = MinecraftClient.getInstance();
            var resources = client.getResourceManager();
            var base = resources.getResource(Identifier.of("kothengine", "textures/bots/" + code + ".png"));
            if (base.isPresent()) {
                NativeImage image;
                try (InputStream stream = base.get().getInputStream()) { image = NativeImage.read(stream); }
                for (String layer : new String[]{"_core", "_eyes"}) {
                    var extra = resources.getResource(Identifier.of("kothengine", "textures/bots/" + code + layer + ".png"));
                    if (extra.isEmpty()) continue;
                    try (InputStream stream = extra.get().getInputStream(); NativeImage over = NativeImage.read(stream)) {
                        for (int y = 0; y < Math.min(image.getHeight(), over.getHeight()); y++)
                            for (int x = 0; x < Math.min(image.getWidth(), over.getWidth()); x++)
                                if ((over.getColorArgb(x, y) >>> 24) > 0) image.setColorArgb(x, y, over.getColorArgb(x, y));
                    }
                }
                Identifier id = Identifier.of("kothclient", "preview/bot_" + code);
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "KOTH bot preview skin " + code, image));
                skin = SkinTextures.create(new AssetInfo.TextureAssetInfo(id, id), null, null, PlayerSkinType.WIDE);
            }
        } catch (Exception | LinkageError error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot load the bot preview skin " + code, error);
        }
        SKINS.put(code, skin);
        return skin;
    }
}
