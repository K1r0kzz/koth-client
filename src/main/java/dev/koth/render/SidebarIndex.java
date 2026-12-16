package dev.koth.render;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.ScoreboardScore;

/**
 * Who has a score in each objective that is being shown. Minecraft looks through every score holder the server ever
 * sent (tens of thousands on some servers) on every frame to find the 15 lines of the sidebar. Only the names are kept
 * here: the scores are read from the scoreboard each time, so a line is never out of date, and a name whose score is
 * gone is dropped when it is read.
 */
public final class SidebarIndex {
    /** Minecraft's scores of one holder (that class is not public). */
    public interface Holder {
        ScoreboardScore koth$score(ScoreboardObjective objective);
    }

    private final Map<ScoreboardObjective, Set<String>> owners = new IdentityHashMap<>();

    /** Same content as Scoreboard.getScoreboardEntries, or null when the scores cannot be read here. */
    public List<ScoreboardEntry> entries(Map<String, ?> scores, ScoreboardObjective objective) {
        Set<String> names = owners.get(objective);
        if (names == null) {
            names = new HashSet<>();
            for (Map.Entry<String, ?> holder : scores.entrySet()) {
                if (!(holder.getValue() instanceof Holder known)) return null;
                if (known.koth$score(objective) != null) names.add(holder.getKey());
            }
            owners.put(objective, names);
        }
        List<ScoreboardEntry> entries = new ArrayList<>(names.size());
        for (Iterator<String> iterator = names.iterator(); iterator.hasNext();) {
            String name = iterator.next();
            ScoreboardScore score = scores.get(name) instanceof Holder holder ? holder.koth$score(objective) : null;
            if (score == null) iterator.remove();
            else entries.add(new ScoreboardEntry(name, score.getScore(), score.getDisplayText(), score.getNumberFormat()));
        }
        return entries;
    }

    /** A holder may have just received its first score in {@code objective}. */
    public void added(String name, ScoreboardObjective objective) {
        Set<String> names = owners.get(objective);
        if (names != null) names.add(name);
    }

    public void removed(ScoreboardObjective objective) { owners.remove(objective); }
}
