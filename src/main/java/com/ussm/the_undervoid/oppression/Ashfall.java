package com.ussm.the_undervoid.oppression;

import java.util.Random;

public final class Ashfall {
    public static final int DURATION = 52 * 20;
    private static final int PERIOD = 9 * 60 * 20;

    private Ashfall() {}

    public static int age(long gameTime, long seed) {
        long cycle = gameTime / PERIOD;
        int offset = new Random(seed ^ cycle * 0x9E3779B97F4A7C15L).nextInt(2100, 7261);
        int age = (int) (gameTime % PERIOD) - offset + 1;
        return age > 0 && age <= DURATION ? age : 0;
    }

    public static boolean still(int age) {
        return age >= 432 && age < 560;
    }

    public static float strength(int age) {
        if (age <= 0 || age > DURATION) return 0;
        if (age <= 432) return Math.clamp(Math.min(age / 220f, (432 - age) / 42f), 0f, 1f);
        return Math.clamp(Math.min((age - 560) / 86f, (DURATION - age) / 224f), 0f, 1f);
    }
}
