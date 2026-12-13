package dev.koth.mixin;

import net.minecraft.client.render.ProjectionMatrix2;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ProjectionMatrix2.class)
public interface FxProjectionInvoker {
    @Invoker("getMatrix") Matrix4f kothFx$matrix(float width, float height);
}
