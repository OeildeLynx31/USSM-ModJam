package com.ussm.the_undervoid.oppression;

import java.util.random.RandomGenerator;

public final class Pressure {
    public enum Cue {
        NONE, FOOTSTEPS, EXHALE, CRACK, MINING, DOUBLE, ASH, CHEST, RUSH, HUSH, WARNING, HUNT,
        ECHO, CAMP, RELIEF, STORM, TRAIL, SOUL_TRAIL,
        STALK, PEEK, BRANCH, CIRCLE, CHIME, CAVERN, DISTANT, WATCH, PASSAGE, ALLY, FILTER, COUGH, GAS, SHELTER, MEMORY, REPLY1, REPLY2, REPLY3, REPLY4, REPLY5, AFTER
    }

    private static final Cue[] SURFACE = {Cue.FOOTSTEPS, Cue.EXHALE, Cue.CRACK, Cue.MINING, Cue.ECHO};
    private static final Cue[] UNEASY = {Cue.DOUBLE, Cue.ASH, Cue.MINING, Cue.FOOTSTEPS, Cue.EXHALE, Cue.ECHO};
    private static final Cue[] DEPTHS = {Cue.MINING, Cue.CHEST, Cue.FOOTSTEPS, Cue.ECHO, Cue.CAMP};
    private static final Cue[] DEEP = {Cue.RUSH, Cue.MINING, Cue.DOUBLE, Cue.CAMP, Cue.ECHO, Cue.EXHALE};
    private final RandomGenerator random;
    private float tension;
    private float attention;
    private int exposure;
    private int next;
    private int rest;
    private int warning;
    private int retry;
    private int silence;
    private boolean underground;
    private Cue last = Cue.NONE;
    private Cue marker;
    private int markerTime;

    public Pressure(RandomGenerator random) {
        this.random = random;
        next = random.nextInt(10, 21);
    }

    public int tension() {
        return (int) tension;
    }

    public int attention() {
        return (int) attention;
    }

    public boolean sheltered() {
        return exposure < 45;
    }

    boolean canDisturb() {
        return exposure >= 28 && attention >= 25 && rest == 0 && warning == 0;
    }

    public boolean ready() {
        return underground && warning >= 10 && silence == 0 && attention >= 95 && retry == 0 && rest == 0;
    }

    public void markTorch(boolean soul) {
        marker = soul ? Cue.SOUL_TRAIL : Cue.TRAIL;
        markerTime = 120;
    }

    public void retryLater() {
        retry = 9;
    }

    public void hunted(int seconds) {
        attention = 12;
        silence = warning = retry = 0;
        rest = seconds;
        next = 25;
    }

    public void warn() {
        exposure = Math.max(exposure, 45);
        silence = 0;
        attention = 80;
        warning = 1;
        rest = retry = 0;
        next = 12;
    }

    public Cue tick(boolean cave, boolean euphoric, boolean troubled, int noise, boolean quiet, float rate) {
        if (markerTime > 0) markerTime--;
        if (rest > 0) rest--;
        if (retry > 0) retry--;
        if (cave != underground) {
            next = Math.max(next, cave ? 16 : 7);
            underground = cave;
        }
        next--;
        if (!cave) {
            exposure = Math.max(0, exposure - 2);
            attention = Math.max(0, attention - 1.8f);
            silence = warning = 0;
            tension = Math.min(100, tension + (troubled ? 1.65f : 1.1f));
            if (next > 0) return Cue.NONE;
            if (tension >= 90) {
                tension = 22;
                next = random.nextInt(26, 43);
                return last = Cue.HUSH;
            }
            next = random.nextInt(12, 24);
            return pick(tension < 42 ? SURFACE : UNEASY);
        }

        exposure = Math.min(120, exposure + 1);
        tension = Math.max(0, tension - 3);
        if (rest > 0) return Cue.NONE;
        float gain = quiet && noise == 0 ? -0.85f : (0.32f + (euphoric ? 0.21f : 0) + noise * 0.31f) * rate;
        attention = Math.clamp(attention + gain, 0f, sheltered() ? 52f : 100f);
        silence = warning > 0 && quiet && noise == 0 ? silence + 1 : 0;
        if (silence >= 6) {
            hunted(18);
            attention = 36;
            return last = Cue.RELIEF;
        }
        if (attention < 55) warning = 0;
        if (attention >= 72 && warning == 0 && next <= 6) {
            warning = 1;
            next = 15;
            return last = Cue.WARNING;
        }
        if (warning > 0) warning++;
        if (next > 0 || exposure < 28 || attention < 25 || silence > 0 || ready()) return Cue.NONE;
        next = random.nextInt(16, 29);
        if (markerTime > 0 && markerTime <= 112 && last != Cue.TRAIL && last != Cue.SOUL_TRAIL && random.nextBoolean()) {
            markerTime = 0;
            return last = marker;
        }
        return pick(attention < 55 ? DEPTHS : DEEP);
    }

    private Cue pick(Cue[] pool) {
        int i = random.nextInt(pool.length);
        if (pool[i] == last) i = (i + 1) % pool.length;
        return last = pool[i];
    }
}
