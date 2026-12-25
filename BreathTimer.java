package dev.mannion.breathing;

final class BreathTimer {
    static final String[] NAMES = {"Long exhale", "Box breathing", "Even breathing"};
    static final String[] GUIDES = {"Inhale 4s  /  Exhale 6s", "Inhale 4s  /  Hold 4s  /  Exhale 4s  /  Hold 4s", "Inhale 4s  /  Exhale 4s"};
    static final int[] MINUTES = {1, 2, 5};
    private static final int[][] STEPS = {{4, 0, 6, 0}, {4, 4, 4, 4}, {4, 0, 4, 0}};
    private static final String[] PHASES = {"Inhale", "Hold", "Exhale", "Hold"};
    private static final int[] CYCLE = {10000, 16000, 8000};

    static final class Frame {
        final int phase, seconds;
        final String label;
        final float breath;

        Frame(int phase, int seconds, float breath) {
            this.phase = phase;
            this.label = PHASES[phase];
            this.seconds = seconds;
            this.breath = breath;
        }
    }

    static Frame at(int pattern, long elapsed) {
        int offset = (int) (Math.max(0L, elapsed) % CYCLE[pattern]);
        for (int i = 0; i < 4; i++) {
            int ms = STEPS[pattern][i] * 1000;
            if (offset < ms) {
                float progress = (float) offset / ms;
                float eased = (float) (0.5 - 0.5 * Math.cos(progress * Math.PI));
                float scale = i == 0 ? eased : i == 1 ? 1 : i == 2 ? 1 - eased : 0;
                return new Frame(i, (ms - offset + 999) / 1000, scale);
            }
            offset -= ms;
        }
        throw new AssertionError("Phase not found");
    }

    // End after an exhale rather than cutting a breath short. The UI shows the actual time.
    static long duration(int pattern, int minutes) {
        int cycle = CYCLE[pattern];
        int afterExhale = cycle - STEPS[pattern][3] * 1000;
        int goal = minutes * 60000;
        return afterExhale + ((goal - afterExhale + cycle / 2) / cycle) * (long) cycle;
    }
}
