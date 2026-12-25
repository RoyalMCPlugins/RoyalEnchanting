package com.mystipixel.royalenchanting.logic;

/** Vanilla's experience curve: what a number of levels is worth in experience points. */
public final class XpPoints {

    private XpPoints() {
    }

    /** Points from {@code level} to the next one. */
    static long toNext(int level) {
        if (level >= 30) {
            return 9L * level - 158;
        }
        if (level >= 15) {
            return 5L * level - 38;
        }
        return 2L * level + 7;
    }

    /** Points from nothing to the start of {@code level}. */
    static double total(int level) {
        double l = level;
        if (level > 31) {
            return 4.5 * l * l - 162.5 * l + 2220;
        }
        if (level > 16) {
            return 2.5 * l * l - 40.5 * l + 360;
        }
        return l * l + 6 * l;
    }

    /**
     * The points a player loses by paying {@code spent} levels. The share of the current level stays as it is,
     * as the game does it.
     *
     * @param level    the player's level before paying
     * @param progress how far they are into it, 0 to 1
     */
    public static long spent(int level, float progress, int spent) {
        if (spent <= 0) {
            return 0;
        }
        int left = Math.max(0, level - spent);
        double before = total(level) + progress * toNext(level);
        double after = total(left) + progress * toNext(left);
        return Math.max(0, Math.round(before - after));
    }
}
