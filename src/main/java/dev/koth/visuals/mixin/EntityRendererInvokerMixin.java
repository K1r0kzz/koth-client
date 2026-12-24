package dev.koth.visuals.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({EntityRenderer.class})
public interface EntityRendererInvokerMixin {
   @Invoker("hasLabel")
   boolean kothv$shouldShowName(Entity entity, double distanceSq);

   @Invoker("getDisplayName")
   @Nullable
   Text kothv$nameTag(Entity entity);
}
