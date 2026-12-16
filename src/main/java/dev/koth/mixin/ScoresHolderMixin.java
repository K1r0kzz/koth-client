package dev.koth.mixin;

import dev.koth.render.SidebarIndex;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardScore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Lets {@link SidebarIndex} read one holder's scores. */
@Mixin(targets = "net.minecraft.scoreboard.Scores")
abstract class ScoresHolderMixin implements SidebarIndex.Holder {
    @Shadow
    public abstract ScoreboardScore get(ScoreboardObjective objective);

    @Override
    public ScoreboardScore koth$score(ScoreboardObjective objective) {
        return get(objective);
    }
}
