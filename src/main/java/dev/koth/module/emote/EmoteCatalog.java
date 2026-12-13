package dev.koth.module.emote;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Complete catalog of 90 distinct procedural 3D emotes & dances for KOTH Client,
 * organized across 8 categories for the multi-page Fortnite-style Emote Wheel.
 */
public final class EmoteCatalog {
    public record Emote(
        String id,
        String name,
        String category,
        String icon,
        String description,
        boolean traversal,
        float cycleSec,
        boolean epic
    ) {}

    public static final String CAT_ALL = "All";
    public static final String CAT_FAVORITES = "★ Favorites";
    public static final List<String> CATEGORIES = List.of(
        CAT_ALL, CAT_FAVORITES,
        "Acrobatics", "Fortnite", "Breakdance", "Combat", "Fitness", "Music", "Social", "Chill"
    );

    private static final List<Emote> ALL;
    private static final Map<String, Emote> BY_ID;

    static {
        List<Emote> list = new ArrayList<>(96);

        // 1. Acrobatics & Flips (12)
        add(list, "backflip", "Backflip", "Acrobatics", "↻", "Explosive 360° backward aerial somersault & heroic landing", false, 1.35f, true);
        add(list, "frontflip", "Frontflip", "Acrobatics", "↺", "High-arc forward 360° somersault with tucked knees", false, 1.30f, true);
        add(list, "double_backflip", "Double Backflip", "Acrobatics", "⟳", "Massive soaring 720° double backward flip", false, 1.75f, true);
        add(list, "side_flip", "Side Flip", "Acrobatics", "⟲", "Sideways 360° aerial tuck roll", false, 1.35f, true);
        add(list, "corkscrew", "Corkscrew", "Acrobatics", "✦", "Twisting 360° diagonal corkscrew aerial flip", false, 1.55f, true);
        add(list, "cartwheel", "Cartwheel", "Acrobatics", "◎", "Smooth hand-over-hand acrobatic cartwheel", false, 1.40f, false);
        add(list, "back_handspring", "Back Handspring", "Acrobatics", "⌒", "Arching backflip rebound pushing off both hands", false, 1.35f, true);
        add(list, "wall_flip", "Wall Flip", "Acrobatics", "↗", "Kick-off vertical boost into a crisp backflip", false, 1.45f, true);
        add(list, "gainer", "Gainer", "Acrobatics", "⤴", "Full open-layout arching backflip", false, 1.50f, true);
        add(list, "butterfly_twist", "Butterfly Twist", "Acrobatics", "❖", "Horizontal martial-arts 360° midair spin", false, 1.45f, true);
        add(list, "air_roll", "Air Roll", "Acrobatics", "∞", "Suspended weightless aerial barrel roll", false, 1.60f, true);
        add(list, "cannonball", "Cannonball", "Acrobatics", "●", "High leap tucked tightly into a spinning ball", false, 1.40f, false);

        // 2. Fortnite & Viral Dances (14)
        add(list, "griddy", "Griddy", "Fortnite", "⚡", "Rhythmic heel-bounce arm-swing groove (traversal)", true, 1.15f, true);
        add(list, "floss", "Floss", "Fortnite", "⇄", "Rapid opposing hip sway & front-to-back arm swing", false, 0.90f, false);
        add(list, "orange_justice", "Orange Justice", "Fortnite", "◈", "Bouncy bent-knee squat with dramatic arm swings & claps", false, 1.45f, true);
        add(list, "take_the_l", "Take the L", "Fortnite", "★", "Forehead L-salute with alternating high-kick hops", false, 0.95f, false);
        add(list, "default_dance", "Default Dance", "Fortnite", "♪", "Iconic clap, hip-pump, step-clap & chest-point finale", false, 3.20f, true);
        add(list, "electro_shuffle", "Electro Shuffle", "Fortnite", "⚡", "Fast shuffle kicks with pumping bent elbows", false, 1.25f, true);
        add(list, "hype", "Hype", "Fortnite", "▲", "High-energy shoot hop with synchronized pumping arms", false, 1.05f, true);
        add(list, "scenario", "Scenario", "Fortnite", "✧", "Smooth rhythmic K-pop footwork & wave arms", false, 1.50f, true);
        add(list, "billy_bounce", "Billy Bounce", "Fortnite", "↗", "Bouncy shoulder groove & gliding stride (traversal)", true, 1.20f, false);
        add(list, "smooth_moves", "Smooth Moves", "Fortnite", "◇", "Sleek pop slide, 360° spin & double-arm point", false, 2.20f, true);
        add(list, "dab", "Dab", "Fortnite", "▸", "Sharp crisp diagonal dab hold & bounce", false, 1.20f, false);
        add(list, "infinite_dab", "Infinite Dab", "Fortnite", "»", "Rapid alternating hyperspeed left-right dabbing", false, 0.65f, true);
        add(list, "gangnam", "Gangnam", "Fortnite", "♦", "Invisible horse-riding bounce & overhead lasso spin", false, 1.10f, false);
        add(list, "macarena", "Macarena", "Fortnite", "♫", "Sequential arms-out, flip, shoulders, hips & turn", false, 3.20f, false);

        // 3. Breakdance & Street (12)
        add(list, "headspin", "Headspin", "Breakdance", "⟳", "Upside-down balanced headspin with helicopter legs", false, 1.05f, true);
        add(list, "windmill", "Windmill", "Breakdance", "✺", "Low tilted continuous breakdance windmill spin", false, 1.15f, true);
        add(list, "flare", "Flare", "Breakdance", "✸", "Dynamic inverted V-leg rotating breakdance flare", false, 1.25f, true);
        add(list, "handstand", "Handstand", "Breakdance", "⊥", "Balanced upside-down handstand with waving legs", false, 1.80f, false);
        add(list, "handstand_spin", "Handstand Spin", "Breakdance", "↻", "Inverted spinning handstand pirouette", false, 1.30f, true);
        add(list, "turtle_freeze", "Turtle Freeze", "Breakdance", "◈", "Low b-boy one-arm stall freeze with hovering legs", false, 1.80f, false);
        add(list, "moonwalk", "Moonwalk", "Breakdance", "☾", "Smooth gliding backward footwork slide (traversal)", true, 1.25f, true);
        add(list, "robot", "Robot", "Breakdance", "▣", "Quantized mechanical 90° snapping robotic moves", false, 2.20f, false);
        add(list, "toprock", "Break Toprock", "Breakdance", "✦", "Bouncy b-boy crossover step & open-chest rhythm", false, 1.35f, false);
        add(list, "helicopter", "Helicopter", "Breakdance", "❖", "Outstretched airplane arms spinning at wild RPM", false, 0.75f, true);
        add(list, "shuffle", "Shuffle", "Breakdance", "⇄", "Fast Melbourne running-man & gliding T-step", false, 0.95f, false);
        add(list, "cossack_kick", "Cossack Kick", "Breakdance", "▾", "Low squatting alternating Slavic kicks with folded arms", false, 0.90f, false);

        // 4. Combat & Anime (14)
        add(list, "naruto_run", "Naruto Run", "Combat", "»", "Deep stealth forward lean with arms swept back (traversal)", true, 0.85f, true);
        add(list, "spinjitzu", "Spinjitzu", "Combat", "✺", "Blazing high-speed vertical tornado spin with aura", false, 0.55f, true);
        add(list, "kamehameha", "Kamehameha", "Combat", "☀", "Hip energy charge-up into full two-hand beam blast", false, 2.80f, true);
        add(list, "super_saiyan", "Super Saiyan", "Combat", "⚡", "Clenched-fist power-up stance roaring skyward with sparks", false, 2.20f, true);
        add(list, "matrix_dodge", "Matrix Dodge", "Combat", "⌒", "Extreme slow-motion backward bullet-time limbo lean", false, 2.40f, true);
        add(list, "roundhouse_kick", "Roundhouse Kick", "Combat", "↻", "High pivoting spinning martial-arts kick", false, 1.25f, true);
        add(list, "tornado_kick", "Tornado Kick", "Combat", "⟳", "Leaping 360° aerial martial-arts spinning kick", false, 1.35f, true);
        add(list, "shadow_boxing", "Shadow Boxing", "Combat", "⚔", "Rapid jab, cross, uppercut & weave boxing combo", false, 1.40f, false);
        add(list, "uppercut", "Uppercut", "Combat", "↑", "Crouching coil into explosive sky-piercing uppercut", false, 1.45f, true);
        add(list, "ninja_spin", "Ninja Spin", "Combat", "✦", "Crouched stealth blade spin with crossed arms", false, 1.15f, true);
        add(list, "samurai_bow", "Samurai Bow", "Combat", "◇", "Dignified deep martial-arts bow of respect", false, 2.20f, false);
        add(list, "sword_flourish", "Sword Flourish", "Combat", "⚔", "Heroic sweeping figure-eight blade twirl", false, 1.70f, true);
        add(list, "magic_cast", "Magic Cast", "Combat", "✧", "Swirling arcane runes rising into a skyward spell", false, 2.10f, true);
        add(list, "telekinesis", "Telekinesis", "Combat", "◉", "Hovering focus with outstretched psychic palms", false, 2.20f, true);

        // 5. Fitness & Stunts (10)
        add(list, "pushups", "Pushups", "Fitness", "═", "Full horizontal floor pushups dipping & pressing up", false, 1.25f, false);
        add(list, "one_arm_pushup", "One-Arm Pushup", "Fitness", "─", "Horizontal one-arm flex pushups, free arm behind back", false, 1.40f, true);
        add(list, "situps", "Sit-ups", "Fitness", "∧", "Lying flat on your back crunching upward rhythmically", false, 1.50f, false);
        add(list, "jumping_jacks", "Jumping Jacks", "Fitness", "✕", "Crisp synchronized star-jumps with overhead claps", false, 0.90f, false);
        add(list, "squats", "Squats", "Fitness", "⌄", "Deep athletic squats with counterbalance arms", false, 1.30f, false);
        add(list, "plank", "Plank", "Fitness", "▬", "Rigid horizontal core plank hold with steady breathing", false, 2.00f, false);
        add(list, "burpees", "Burpees", "Fitness", "↕", "Sky leap, drop to floor plank, pop right back up", false, 1.90f, false);
        add(list, "star_jump", "Star Jump", "Fitness", "★", "Explosive midair X-shaped star leap", false, 1.35f, true);
        add(list, "splits", "Splits", "Fitness", "⊥", "Low wide acrobatic leg split with raised arms", false, 2.20f, false);
        add(list, "boxer_shuffle", "Boxer Shuffle", "Fitness", "⇄", "Agile bouncing fighter footwork with tight guard", false, 0.95f, false);

        // 6. Music & Party (10)
        add(list, "air_guitar", "Air Guitar", "Music", "♪", "Wide rockstar stance shredding chords & headbanging", false, 1.35f, true);
        add(list, "drum_solo", "Drum Solo", "Music", "♫", "Rapid alternating drumstick pounding & cymbal crash", false, 0.85f, true);
        add(list, "dj_scratch", "DJ Scratch", "Music", "◎", "One hand on headphones, other scratching the deck", false, 1.05f, true);
        add(list, "violin", "Violin", "Music", "♪", "Elegant tucked chin & sweeping classical bow arm", false, 1.80f, false);
        add(list, "conductor", "Conductor", "Music", "✧", "Sweeping orchestral maestro baton figure-eights", false, 1.70f, false);
        add(list, "salsa", "Salsa", "Music", "♫", "Lively hip-sway Latin partner-frame groove", false, 1.25f, false);
        add(list, "ballet_pirouette", "Ballet Pirouette", "Music", "↻", "Graceful overhead-arms vertical ballet spin", false, 1.20f, true);
        add(list, "irish_jig", "Irish Jig", "Music", "♪", "Stiff upper body with blazing fast alternating tap kicks", false, 0.80f, false);
        add(list, "disco_point", "Disco Point", "Music", "↗", "Classic Saturday Night Fever high-to-low diagonal point", false, 1.40f, true);
        add(list, "headbang", "Headbang", "Music", "⚡", "Heavy-metal rhythmic head thrash & fist pumping", false, 0.70f, false);

        // 7. Social & Reactions (10)
        add(list, "wave", "Wave", "Social", "☀", "Friendly enthusiastic overhead hand wave", false, 1.30f, false);
        add(list, "salute", "Salute", "Social", "★", "Crisp straight-backed military brow salute", false, 2.00f, false);
        add(list, "clap", "Clap", "Social", "✦", "Rhythmic upbeat chest-level applause", false, 0.85f, false);
        add(list, "slow_clap", "Slow Clap", "Social", "◇", "Dramatic sarcastic slow applause with slight tilt", false, 1.85f, false);
        add(list, "facepalm", "Facepalm", "Social", "×", "Exasperated palm slapped onto face with slow head shake", false, 2.00f, false);
        add(list, "laugh", "Laugh", "Social", "☺", "Hunched-over belly laugh shaking & knee slapping", false, 1.05f, false);
        add(list, "shrug", "Shrug", "Social", "¯", "Palms-out lifted shoulders & quizzical head tilt", false, 1.80f, false);
        add(list, "victory_fist", "Victory Fist", "Social", "▲", "Triumphant double-fist pump jump celebration", false, 1.30f, true);
        add(list, "drop_mic", "Drop Mic", "Social", "↓", "Smug outstretched arm dropping the mic & leaning back", false, 2.20f, false);
        add(list, "crown_flex", "Crown Flex", "Social", "♛", "Pointing at your crown then flexing both biceps", false, 2.00f, true);

        // 8. Chill, Sci-Fi & Funny (8)
        add(list, "levitate", "Levitate", "Chill", "◈", "Serene floating meditation hovering gently in midair", false, 2.60f, true);
        add(list, "ascend", "Ascend", "Chill", "✦", "Dramatic glowing levitation rising with arms spread wide", false, 2.80f, true);
        add(list, "zero_g_tumble", "Zero-G Tumble", "Chill", "∞", "Dreamy weightless slow-motion space tumble", false, 3.40f, true);
        add(list, "tpose_glide", "T-Pose Glide", "Chill", "┬", "Iconic rigid T-pose gliding ominously (traversal)", true, 2.00f, false);
        add(list, "sit", "Sit", "Chill", "▭", "Relaxed seated pose with gently swinging legs", false, 2.40f, false);
        add(list, "sleep", "Sleep", "Chill", "☾", "Lying peacefully flat on the ground breathing softly", false, 3.00f, false);
        add(list, "zombie_walk", "Zombie Walk", "Chill", "☣", "Stiff outstretched arms shambling side-to-side (traversal)", true, 1.40f, false);
        add(list, "chicken_dance", "Chicken Dance", "Chill", "❖", "Flapping bent elbows, goofy knee dip & bouncy spin", false, 1.35f, false);

        ALL = Collections.unmodifiableList(list);
        Map<String, Emote> map = new LinkedHashMap<>();
        for (Emote e : ALL) map.put(e.id(), e);
        BY_ID = Collections.unmodifiableMap(map);
    }

    private EmoteCatalog() {}

    private static void add(List<Emote> list, String id, String name, String category, String icon,
                            String description, boolean traversal, float cycleSec, boolean epic) {
        list.add(new Emote(id, name, category, icon, description, traversal, cycleSec, epic));
    }

    public static List<Emote> all() { return ALL; }

    public static Emote byId(String id) { return id == null ? null : BY_ID.get(id); }

    public static Emote byNameOrId(String query) {
        if (query == null || query.isBlank()) return null;
        String q = query.strip().toLowerCase(Locale.ROOT);
        Emote exact = BY_ID.get(q.replace(' ', '_').replace('-', '_'));
        if (exact != null) return exact;
        for (Emote e : ALL) {
            if (e.name().equalsIgnoreCase(q) || e.id().equalsIgnoreCase(q)) return e;
        }
        for (Emote e : ALL) {
            if (e.name().toLowerCase(Locale.ROOT).contains(q)) return e;
        }
        return null;
    }

    public static List<Emote> filter(String category, String query, List<String> favorites) {
        String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<Emote> out = new ArrayList<>();
        for (Emote e : ALL) {
            if (CAT_FAVORITES.equals(category)) {
                if (favorites == null || !favorites.contains(e.id())) continue;
            } else if (category != null && !category.isEmpty() && !CAT_ALL.equals(category)) {
                if (!e.category().equalsIgnoreCase(category)) continue;
            }
            if (!q.isEmpty()
                && !e.name().toLowerCase(Locale.ROOT).contains(q)
                && !e.category().toLowerCase(Locale.ROOT).contains(q)
                && !e.description().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(e);
        }
        return out;
    }
}
