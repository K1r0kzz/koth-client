package dev.koth.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import java.util.List;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Streamproof draws the prepared vanilla HUD twice: on the frame you see and on the clean one for the capture. */
@Mixin(GuiRenderer.class)
public interface StreamproofGuiAccessor {
    @Invoker("prepare") void koth$prepare();
    @Invoker("renderPreparedDraws") void koth$renderPreparedDraws(GpuBufferSlice fog);
    /** Prepared meshes are closed once uploaded; they must leave the list before the renderer prepares again. */
    @Accessor("preparations") List<?> koth$preparations();
    @Accessor("draws") List<?> koth$draws();
}
