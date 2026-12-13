package dev.koth.module.visual.sky;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import dev.koth.client.KothClient;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;

public final class KothSkyPipelines {
    private static final RenderPipeline[] SKY = variants("sky");
    private static final RenderPipeline[] SPACE = variants("sky_space");
    private static final RenderPipeline[] BODIES = variants("sky_body");

    public static RenderPipeline sky(int quality) { return SKY[quality]; }
    public static RenderPipeline skySpace(int quality) { return SPACE[quality]; }
    public static RenderPipeline skyBodies(int quality) { return BODIES[quality]; }

    private static RenderPipeline[] variants(String shader) {
        return new RenderPipeline[]{build(shader, 0), build(shader, 1), build(shader, 2)};
    }

    private static RenderPipeline build(String shader, int quality) {
        var builder = RenderPipeline.builder()
            .withLocation(id("pipeline/" + shader + "_" + quality))
            .withVertexShader(id(shader.equals("sky_body") ? "core/sky_body" : "core/sky"))
            .withFragmentShader(id("core/" + shader))
            .withShaderDefine("QUALITY", quality)
            .withUniform("SkyParams", UniformType.UNIFORM_BUFFER)
            .withSampler("NoiseSampler");
        switch (shader) {
            case "sky_space" -> builder.withoutBlend();
            case "sky" -> builder.withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withSampler("SpaceSampler").withBlend(BlendFunction.TRANSLUCENT);
            default -> builder.withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA);
        }
        return builder.withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withCull(false).withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES).build();
    }

    private static Identifier id(String path) { return Identifier.of("kothclient", path); }
}
