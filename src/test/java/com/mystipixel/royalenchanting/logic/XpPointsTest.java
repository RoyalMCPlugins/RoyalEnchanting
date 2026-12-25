package com.mystipixel.royalenchanting.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XpPointsTest {

    @Test
    void totalsAddUpLevelByLevel() {
        long sum = 0;
        for (int level = 0; level < 100; level++) {
            assertEquals(sum, XpPoints.total(level), "level " + level);
            sum += XpPoints.toNext(level);
        }
    }

    @Test
    void sameLevelsCostMorePointsHigherUp() {
        assertEquals(55, XpPoints.spent(5, 0f, 5));
        assertEquals(1395, XpPoints.spent(30, 0f, 30));
        assertEquals(485, XpPoints.spent(30, 0f, 5));
        assertTrue(XpPoints.spent(60, 0f, 5) > XpPoints.spent(30, 0f, 5));
    }

    @Test
    void theShareOfTheLevelCounts() {
        // level 5 needs 17 points for the next, level 0 needs 7
        assertEquals(60, XpPoints.spent(5, 0.5f, 5));
    }

    @Test
    void nothingSpentIsNothing() {
        assertEquals(0, XpPoints.spent(30, 0.5f, 0));
        assertEquals(0, XpPoints.spent(0, 0f, 0));
    }

    @Test
    void shippedPayRisesWithThePoints() {
        assertEquals(27.5, pay(5, 0, 5, 50), 1e-9);
        assertEquals(697.5, pay(30, 0, 30, 50), 1e-9);
        for (int level = 5; level <= 100; level++) {
            for (int levels : new int[]{5, 10, 15, 20, 30}) {
                if (levels <= level) {
                    assertTrue(pay(level, 0, levels, 50) <= levels * 50 * 0.5 + 1e-9);
                }
            }
        }
    }

    private static double pay(int level, float progress, int levels, int job) {
        String formula = com.mystipixel.royalenchanting.config.Settings.JOB_MONEY;
        return Expression.evaluate(Placeholders.apply(formula, java.util.Map.of(
                "xp_points", Long.toString(XpPoints.spent(level, progress, levels)),
                "levels", Integer.toString(levels),
                "job_level", Integer.toString(job))));
    }
}
