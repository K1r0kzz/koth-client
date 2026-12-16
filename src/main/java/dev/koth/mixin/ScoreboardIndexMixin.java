package dev.koth.mixin;

import dev.koth.render.SidebarIndex;
import java.util.Collection;
import java.util.Map;
import net.minecraft.scoreboard.ScoreAccess;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ServerScoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The sidebar asks {@link SidebarIndex} for its entries instead of looking through every score holder each frame. */
@Mixin(Scoreboard.class)
abstract class ScoreboardIndexMixin {
    @Shadow @Final
    private Map<String, ?> scores;
    @Unique
    private SidebarIndex koth$index;

    @Inject(method = "getScoreboardEntries", at = @At("HEAD"), cancellable = true)
    private void koth$indexedEntries(ScoreboardObjective objective, CallbackInfoReturnable<Collection<ScoreboardEntry>> result) {
        // The built-in server keeps its own scoreboard and does not draw it.
        if ((Object) this instanceof ServerScoreboard) return;
        if (koth$index == null) koth$index = new SidebarIndex();
        var entries = koth$index.entries(scores, objective);
        if (entries != null) result.setReturnValue(entries);
    }

    /** The only way the client gives a holder a new score. */
    @Inject(method = "getOrCreateScore(Lnet/minecraft/scoreboard/ScoreHolder;Lnet/minecraft/scoreboard/ScoreboardObjective;Z)Lnet/minecraft/scoreboard/ScoreAccess;", at = @At("HEAD"))
    private void koth$scoreAdded(ScoreHolder holder, ScoreboardObjective objective, boolean forceWritable, CallbackInfoReturnable<ScoreAccess> result) {
        if (koth$index != null) koth$index.added(holder.getNameForScoreboard(), objective);
    }

    @Inject(method = "removeObjective", at = @At("HEAD"))
    private void koth$objectiveRemoved(ScoreboardObjective objective, CallbackInfo info) {
        if (koth$index != null) koth$index.removed(objective);
    }
}
