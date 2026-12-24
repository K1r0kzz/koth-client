package dev.koth.visuals.render;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents.Animator;

public interface SpriteContentsAccess {
   NativeImage[] kothv$images();

   Animator kothv$animation();
}
