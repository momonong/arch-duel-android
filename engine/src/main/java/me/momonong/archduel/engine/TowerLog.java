package me.momonong.archduel.engine;

/** Persist drafts, evidence and best performance together. A reroll cannot erase a clear. */
public record TowerLog(int seed, int stars, int misses, boolean assisted, boolean predicted,
                       int left, int right, boolean submitted, boolean cleared, boolean bonus) {
    public static TowerLog start() {
        return new TowerLog(0, 0, 0, false, false, -1, -1, false, false, false);
    }

    public TowerLog reroll() {
        return new TowerLog(seed % 100000 + 1, stars, misses, false, false, -1, -1, false, false, bonus);
    }

    public TowerLog hint() {
        return new TowerLog(seed, stars, misses, true, predicted, left, right, submitted, cleared, bonus);
    }

    private TowerLog missed(boolean code) {
        return new TowerLog(seed, stars, Math.min(99999, misses + 1), true, predicted, left, right, code, false, bonus);
    }

    public TowerLog markRemoved(java.util.List<Integer> marked) {
        if (predicted) return this;
        var input = TowerProblem.REMOVE.roll(seed);
        if (marked.size() != new java.util.HashSet<>(marked).size()) return missed(false);
        for (int i = 0; i < input.values().length; i++) {
            if (marked.contains(i) != (input.values()[i] == input.target())) return missed(false);
        }
        return answer(TowerProblem.REMOVE, Integer.toString(input.values().length - marked.size()));
    }

    public TowerLog answer(TowerProblem p, String guess) {
        if (predicted) return this;
        if (!TowerMachine.predict(p, p.roll(seed), guess)) return missed(false);
        return new TowerLog(seed, Math.max(stars, 1), misses, assisted, true, left, right, false, false, bonus);
    }

    public TowerLog choose(int slot, int index) {
        if (!predicted || cleared || index < 0 || index > 2 || slot < 0 || slot > 1) return this;
        return new TowerLog(seed, stars, misses, assisted, true, slot == 0 ? index : left,
                slot == 1 ? index : right, false, false, bonus);
    }

    public TowerLog submit(TowerProblem p) {
        if (!predicted || cleared || submitted || left < 0 || right < 0) return this;
        if (!TowerMachine.judge(p, p.roll(seed), left, right).ok()) return missed(true);
        int award = seed == 0 ? 2 : assisted ? 3 : 4;
        return new TowerLog(seed, Math.max(stars, award), misses, assisted, true, left, right, true, true, bonus);
    }

    public record Budget(long checks, int slots, boolean success) {}
    public static Budget measure(boolean hash, int n, long checkLimit, int slotLimit) {
        long checks = hash ? n : TowerTrial.counts(n).pairs();
        int slots = hash ? n - 1 : 0;
        return new Budget(checks, slots, checks <= checkLimit && slots <= slotLimit);
    }
    public TowerLog seal(TowerProblem p, boolean hash) {
        if (!cleared || !p.boss() || bonus) return this;
        boolean pass = (p == TowerProblem.PAIRS ? measure(hash, 10000, 100000, 10000)
                : measure(hash, 100, 5000, 0)).success;
        return new TowerLog(seed, stars, pass ? misses : Math.min(99999, misses + 1), assisted,
                true, left, right, true, true, pass);
    }
    public String save() {
        return seed + "," + stars + "," + misses + "," + assisted + "," + predicted + "," + left + ","
                + right + "," + submitted + "," + cleared + "," + bonus;
    }

    public static TowerLog restore(String raw) {
        if (raw == null || raw.length() > 80) return start();
        String[] parts = raw.split(",", -1);
        if (parts.length != 10) return start();
        try {
            TowerLog log = new TowerLog(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                    Boolean.parseBoolean(parts[3]), Boolean.parseBoolean(parts[4]), Integer.parseInt(parts[5]),
                    Integer.parseInt(parts[6]), Boolean.parseBoolean(parts[7]), Boolean.parseBoolean(parts[8]),
                    Boolean.parseBoolean(parts[9]));
            if (!log.save().equals(raw) || log.seed < 0 || log.seed > 100000 || log.stars < 0 || log.stars > 4
                    || log.misses < 0 || log.misses > 99999 || log.left < -1 || log.left > 2 || log.right < -1 || log.right > 2
                    || log.submitted && (!log.predicted || log.left < 0 || log.right < 0)
                    || log.cleared && (!log.submitted || log.stars < 2)) return start();
            return log;
        } catch (NumberFormatException invalid) {
            return start();
        }
    }
}
