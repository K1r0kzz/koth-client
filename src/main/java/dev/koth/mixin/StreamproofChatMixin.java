package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.hud.KothCapture;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamproof: lines KOTH writes into the chat show on the private frame only. */
@Mixin(ChatHud.class)
abstract class StreamproofChatMixin {
    @Shadow @Final private List<ChatHudLine.Visible> visibleMessages;

    @Unique private final Set<ChatHudLine> koth$clientLines = Collections.newSetFromMap(new WeakHashMap<>());
    @Unique private final Set<ChatHudLine.Visible> koth$clientVisible = Collections.newSetFromMap(new WeakHashMap<>());
    @Unique private boolean koth$adding;
    @Unique private List<ChatHudLine.Visible> koth$allLines;

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
        at = @At("HEAD"))
    private void kothStreamproof$tagLine(Text message, MessageSignatureData signature, MessageIndicator indicator,
                                         CallbackInfo callback) {
        koth$adding = KothCapture.isClientChat();
    }

    @Inject(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
        at = @At("RETURN"))
    private void kothStreamproof$tagDone(Text message, MessageSignatureData signature, MessageIndicator indicator,
                                         CallbackInfo callback) {
        koth$adding = false;
    }

    @Inject(method = "addMessage(Lnet/minecraft/client/gui/hud/ChatHudLine;)V", at = @At("HEAD"))
    private void kothStreamproof$rememberLine(ChatHudLine line, CallbackInfo callback) {
        if (koth$adding) koth$clientLines.add(line);
    }

    /** Every wrapped row of a KOTH line, also when the chat rebuilds its rows after a resize. */
    @WrapOperation(method = "addVisibleMessage", at = @At(value = "INVOKE",
        target = "Ljava/util/List;addFirst(Ljava/lang/Object;)V", remap = false))
    private void kothStreamproof$markRow(List<Object> rows, Object row, Operation<Void> original,
                                         @Local(argsOnly = true) ChatHudLine line) {
        if (koth$adding || koth$clientLines.contains(line)) koth$clientVisible.add((ChatHudLine.Visible) row);
        original.call(rows, row);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V",
        at = @At("HEAD"))
    private void kothStreamproof$hideRows(DrawContext context, TextRenderer text, int tick, int mouseX, int mouseY,
                                          boolean interactable, boolean expanded, CallbackInfo callback) {
        if (!KothCapture.publicPass() || koth$clientVisible.isEmpty()) return;
        koth$allLines = new ArrayList<>(visibleMessages);
        visibleMessages.removeIf(koth$clientVisible::contains);
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/font/TextRenderer;IIIZZ)V",
        at = @At("RETURN"))
    private void kothStreamproof$restoreRows(DrawContext context, TextRenderer text, int tick, int mouseX, int mouseY,
                                             boolean interactable, boolean expanded, CallbackInfo callback) {
        if (koth$allLines == null) return;
        visibleMessages.clear();
        visibleMessages.addAll(koth$allLines);
        koth$allLines = null;
    }
}
