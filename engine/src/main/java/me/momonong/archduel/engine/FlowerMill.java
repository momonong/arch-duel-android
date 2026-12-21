package me.momonong.archduel.engine;

/** Two tiny, synthetic production lines. Each sensor has two possible readings.
 * The classifier learns a majority label per reading from the six approved examples. */
public record FlowerMill(int lot, int sorted, boolean missed, Lens lens, Stage stage, int failures) {
    public static final int SIZE = 6;
    public enum Lens { BOX, STAMP, LENGTH, WEIGHT }
    public enum Stage { SORT, EQUIP, TRIAL, REPORT }

    public record Item(int label, int box, int length, int weight) {
        public int reading(Lens sensor, boolean live) {
            return switch (sensor) {
                case BOX -> box;
                case LENGTH -> length;
                case WEIGHT -> weight;
                case STAMP -> live ? -1 : label;
            };
        }
    }

    // Order in each row: actual category, crate colour, physical length, weight.
    private static final Item[][] ARCHIVE = {
        { new Item(0,0,0,0), new Item(1,1,1,1), new Item(1,1,1,0),
          new Item(0,0,0,1), new Item(1,1,1,1), new Item(0,0,0,0) },
        { new Item(1,0,1,1), new Item(0,1,0,0), new Item(0,0,0,0),
          new Item(1,0,1,1), new Item(1,1,1,1), new Item(0,1,0,0) }
    };
    private static final Item[][] INCOMING = {
        { new Item(0,1,0,0), new Item(1,0,1,0), new Item(0,0,0,1),
          new Item(0,1,0,1), new Item(1,1,1,1), new Item(1,0,1,0) },
        { new Item(0,0,1,0), new Item(1,1,0,1), new Item(1,0,1,1),
          new Item(0,1,0,0), new Item(1,0,0,1), new Item(0,0,1,0) }
    };

    public static FlowerMill start() { return new FlowerMill(0, 0, false, null, Stage.SORT, 0); }
    public Item example(int i) { return ARCHIVE[lot][i]; }
    public Item arrival(int i) { return INCOMING[lot][i]; }
    public FlowerMill sort(int bin) {
        if (stage != Stage.SORT || bin < 0 || bin > 1) return this;
        boolean wrong = bin != example(sorted).label;
        int count = wrong ? sorted : sorted + 1;
        return new FlowerMill(lot, count, wrong, null, count == SIZE ? Stage.EQUIP : Stage.SORT, failures);
    }

    public FlowerMill fit(Lens sensor) {
        if ((stage != Stage.EQUIP && stage != Stage.TRIAL) || sensor == null) return this;
        return new FlowerMill(lot, sorted, false, sensor, Stage.TRIAL, failures);
    }

    private int classify(Item item, boolean live) {
        if (lens == null) return -1;
        int value = item.reading(lens, live);
        if (value < 0) return -1;
        int balance = 0;
        for (Item taught : ARCHIVE[lot]) {
            if (taught.reading(lens, false) == value) balance += taught.label == 1 ? 1 : -1;
        }
        return balance > 0 ? 1 : 0;
    }
    public int trainingHits() {
        int hits = 0;
        for (Item item : ARCHIVE[lot]) if (classify(item, false) == item.label) hits++;
        return hits;
    }
    public int prediction(int i) {
        return stage == Stage.REPORT ? classify(arrival(i), true) : -1;
    }
    public int hits() {
        int hits = 0;
        for (int i = 0; i < SIZE; i++) if (prediction(i) == arrival(i).label) hits++;
        return hits;
    }
    public boolean passed() { return stage == Stage.REPORT && hits() == SIZE; }
    public boolean complete() { return lot == 1 && passed(); }
    public FlowerMill ship() {
        if (stage != Stage.TRIAL) return this;
        FlowerMill result = new FlowerMill(lot, sorted, false, lens, Stage.REPORT, failures);
        if (result.passed()) return result;
        return new FlowerMill(lot, sorted, false, lens, Stage.REPORT, Math.min(999, failures + 1));
    }
    /** Run the same arrivals through the other line without touching the player's record. */
    public FlowerMill comparison() {
        if (stage != Stage.REPORT) return this;
        Lens alternative = passed() ? (lot == 0 ? Lens.BOX : Lens.LENGTH)
                                    : (lot == 0 ? Lens.LENGTH : Lens.WEIGHT);
        return new FlowerMill(lot, SIZE, false, alternative, Stage.REPORT, failures);
    }
    public FlowerMill next() {
        if (stage != Stage.REPORT || complete()) return this;
        return new FlowerMill(passed() ? 1 : lot, SIZE, false, null, Stage.EQUIP, failures);
    }

    public String encode() {
        return lot + "," + sorted + "," + (missed ? 1 : 0) + "," +
                (lens == null ? "-" : lens.name()) + "," + stage.name() + "," + failures;
    }
    public static FlowerMill restore(String save) {
        if (save == null || save.length() > 40) return start();
        String[] f = save.split(",", -1);
        if (f.length != 6) return start();
        try {
            FlowerMill m = new FlowerMill(Integer.parseInt(f[0]), Integer.parseInt(f[1]), f[2].equals("1"),
                    f[3].equals("-") ? null : Lens.valueOf(f[3]), Stage.valueOf(f[4]), Integer.parseInt(f[5]));
            if (!save.equals(m.encode()) || m.lot < 0 || m.lot > 1 || m.sorted < 0 || m.sorted > SIZE
                    || (m.stage == Stage.SORT) != (m.sorted < SIZE)
                    || (m.stage == Stage.TRIAL || m.stage == Stage.REPORT) != (m.lens != null)
                    || (m.lot == 1 && m.sorted != SIZE) || (m.missed && m.stage != Stage.SORT)
                    || m.failures < 0 || m.failures > 999) return start();
            return m;
        } catch (IllegalArgumentException badSave) {
            return start();
        }
    }
}
