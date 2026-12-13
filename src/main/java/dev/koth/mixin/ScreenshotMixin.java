package dev.koth.mixin;

import dev.koth.module.KothScreenshots;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screenshot Manager: told about each screenshot once Minecraft has written the file. */
@Mixin(ScreenshotRecorder.class)
public abstract class ScreenshotMixin {
    // The IO-worker lambda of saveScreenshot that writes the image and posts the chat message.
    @Inject(method = "method_22691", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/texture/NativeImage;writeTo(Ljava/io/File;)V", shift = At.Shift.AFTER))
    private static void koth$saved(NativeImage image, File file, Consumer<Text> messages, CallbackInfo callback) {
        try {
            KothScreenshots.saved(file);
        } catch (RuntimeException | LinkageError ignored) {
            // Never stop Minecraft from finishing its own screenshot.
        }
    }
}
