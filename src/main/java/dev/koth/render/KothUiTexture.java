package dev.koth.render;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;

/** Filters rasterized UI artwork when Minecraft scales the viewport. */
public final class KothUiTexture extends NativeImageBackedTexture {
    public KothUiTexture(Supplier<String> label, NativeImage image) {
        super(label, image);
        sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
    }
}
