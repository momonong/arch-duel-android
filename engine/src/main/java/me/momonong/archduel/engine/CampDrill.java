package me.momonong.archduel.engine;

/** An offline practice order. The two benches work concurrently and finish one crate every two beats. */
public enum CampDrill {
    ORDER, EVIDENCE, DISPATCH, REPORT;

    public static final int CRATES = 4;
    public static final int DEADLINE = 4;

    public CampDrill accept() { return this == ORDER ? EVIDENCE : this; }

    public CampDrill cite(boolean hasBenchCounts) {
        return this == EVIDENCE && hasBenchCounts ? DISPATCH : this;
    }

    public record Run(int left, int right) {
        public int beats() { return 2 * Math.max(left, right); }
        public boolean onTime() { return beats() <= DEADLINE; }
    }

    public static Run simulate(boolean splitLoad) {
        int left = splitLoad ? CRATES / 2 : CRATES;
        return new Run(left, CRATES - left);
    }

    public CampDrill dispatch(boolean splitLoad) {
        return this == DISPATCH && simulate(splitLoad).onTime() ? REPORT : this;
    }
}
