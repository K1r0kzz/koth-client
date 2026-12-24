package dev.koth.visuals.mixin;

import java.util.Map;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({RenderSetup.class})
public interface RenderSetupAccessorMixin {
   @Accessor("textures")
   Map<String, Object> kothv$textures();

   @Accessor("layeringTransform")
   LayeringTransform kothv$layeringTransform();

   @Accessor("translucent")
   boolean kothv$sortOnUpload();
}
