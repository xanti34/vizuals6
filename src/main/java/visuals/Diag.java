package visuals;

/** Счётчики событий: показывают, что реально доходит до мода. */
public class Diag {
    public static int hud, world, hand, attack, jump, highlight, fov, ticks, fallbackHits, fallbackJumps;

    public static String text() {
        return "hud=" + hud + " world=" + world + " hand=" + hand + " attack=" + attack
                + " jump=" + jump + " highlight=" + highlight + " fov=" + fov + " ticks=" + ticks
                + " fbHit=" + fallbackHits + " fbJump=" + fallbackJumps;
    }
}
