package dev.koth.ui.preview;

import static dev.koth.ui.preview.PreviewPainter.ellipseGlow;
import static dev.koth.ui.preview.PreviewPainter.glow;

/**
 * The player preview of the utility bots: the bot's own character (see {@link BotAvatar}) on the studio turntable,
 * lit softly in the bot's colours. Nothing else is drawn around it.
 */
final class BotPreview {
    enum Bot {
        MINER(0xFFFFB547, 0xFFFF6A3D, "areaminer"),
        BUILDER(0xFF5EF2C6, 0xFF4AA8FF, "autobuilder"),
        PILOT(0xFF58D6FF, 0xFFA98BFF, "elytrapilot"),
        FINDER(0xFFB78CFF, 0xFF6E8BFF, "elytrafinder"),
        AUCTION(0xFFFFD86B, 0xFF7CF29A, "auctionflipper"),
        VILLAGER(0xFF6CF08F, 0xFF37D2C8, "villagertrade"),
        TPA(0xFFFF7AC8, 0xFFA78BFF, "tpahere"),
        RTP(0xFFFF6B6B, 0xFFFFB15E, "rtpbasealert"),
        SPAWNER(0xFFFF4D6D, 0xFFC25BFF, "spawnerprotect");

        final int c1, c2;
        final String word;

        Bot(int c1, int c2, String word) {
            this.c1 = c1;
            this.c2 = c2;
            this.word = word;
        }
    }

    private BotPreview() {}

    static Bot of(PreviewScene.Spec spec) {
        for (Bot bot : Bot.values()) if (spec.key().contains(bot.word)) return bot;
        return null;
    }

    static boolean is(PreviewScene.Spec spec) {
        return of(spec) != null;
    }

    /** The miner and builder swing their tool now and then; the rest stand still. */
    static PreviewPainter.Pose pose(PreviewScene.Spec spec, double t) {
        return switch (of(spec)) {
            case MINER, BUILDER -> {
                double p = (t / 1.6) % 1;
                yield new PreviewPainter.Pose(false, p < .3 ? (float) (p / .3) : 0, 0, 0, 0);
            }
            default -> PreviewPainter.Pose.STILL;
        };
    }

    /** Paints a layer; a painting error only drops the glow for the frame, it never takes the game down. */
    static void safe(PreviewPainter.Frame f, PreviewScene.Spec spec, boolean front) {
        var saved = f.g.getTransform();
        var clip = f.g.getClip();
        var composite = f.g.getComposite();
        try {
            if (front) front(f, spec);
            else back(f, spec);
        } catch (RuntimeException error) {
            // Leave the studio as it was.
        } finally {
            f.g.setTransform(saved);
            f.g.setClip(clip);
            f.g.setComposite(composite);
        }
    }

    static void back(PreviewPainter.Frame f, PreviewScene.Spec spec) {
        Bot bot = of(spec);
        float breathe = f.motion ? .5f + .5f * (float) Math.sin(f.t * 1.3) : .5f;
        ellipseGlow(f.g, f.cx(), f.feet(), f.s() * .9f, f.s() * .2f, bot.c1, .22f + .06f * breathe);
        glow(f.g, f.cx(), f.chest(), f.s() * 1.05f, bot.c2, .07f + .03f * breathe);
    }

    static void front(PreviewPainter.Frame f, PreviewScene.Spec spec) {
        // The character speaks for itself.
    }
}
