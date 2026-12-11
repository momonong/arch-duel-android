package me.momonong.archduel.engine;

/** The trial owns its own route and evidence. An opened chest costs one point exactly once. */
public record TowerTrial(Room room, boolean challenge, int key, String order, int scale,
                         boolean resized, String bags, boolean solved) {
    public enum Room { CHESTS, HALL, RACE, PACK, INTERVIEW, CLEAR }
    public record Counts(int direct, int binary, int linear, long pairs) {}
    private static final int[] SIZES = {5, 10, 100, 1_000, 10_000, 1_000_000};

    public static TowerTrial story() {
        return new TowerTrial(Room.CHESTS, false, 3, "", 2, false, "", false);
    }

    public static TowerTrial challenge(int key) {
        if (key < 0 || key >= 5) throw new IllegalArgumentException("Unknown chest");
        return new TowerTrial(Room.CHESTS, true, key, "", 2, false, "", false);
    }

    public int energy() { return 5 - order.length(); }
    public int hallSize() { return challenge ? 50 + 10 * key : 100; }
    public int visibleChecks(int frame) {
        return solved ? hallSize() : Math.min(hallSize(), Math.max(frame, 0));
    }
    public int slots(boolean copyAll) { return copyAll ? size() : 1; }
    public int size() { return SIZES[scale]; }
    public static int lastScale() { return SIZES.length - 1; }

    public static Counts counts(int n) {
        if (n < 1) throw new IllegalArgumentException("Empty collection");
        // Successful binary search in a sorted array, and distinct unordered pairs.
        return new Counts(1, Integer.SIZE - Integer.numberOfLeadingZeros(n), n, (long) n * (n - 1) / 2);
    }

    public TowerTrial open(int index) {
        if (room != Room.CHESTS || solved || index < 0 || index >= 5 || order.contains(String.valueOf(index))) return this;
        return new TowerTrial(room, challenge, key, order + index, scale, false, "", index == key);
    }

    public TowerTrial resize(int position) {
        if ((room != Room.RACE && room != Room.PACK) || position < 0 || position >= SIZES.length || position == scale) return this;
        return new TowerTrial(room, challenge, key, order, position, true, bags, solved);
    }

    public TowerTrial tryBag(boolean all) {
        if (room != Room.PACK || solved) return this;
        String selected = all ? "A" : "P";
        String history = bags.replace(selected, "") + selected;
        return new TowerTrial(room, challenge, key, order, scale, resized, history, false);
    }

    public String solution() {
        return switch (room) {
            case HALL -> String.valueOf(hallSize());
            case RACE -> "pairs";
            case PACK -> "cursor";
            case INTERVIEW -> "O(n)";
            default -> "";
        };
    }

    public TowerTrial answer(String choice) {
        if (solved || solution().isEmpty() || !solution().equals(choice)) return this;
        if (room == Room.RACE && !resized || room == Room.PACK && bags.length() < 2) return this;
        return new TowerTrial(room, challenge, key, order, scale, resized, bags, true);
    }

    public TowerTrial next() {
        if (!solved || room == Room.CLEAR) return this;
        Room next = Room.values()[room.ordinal() + 1];
        return new TowerTrial(next, challenge, key, order, scale, false, "", next == Room.CLEAR);
    }

    public String save() {
        return String.join("|", room.name(), challenge ? "1" : "0", String.valueOf(key), order,
                String.valueOf(scale), resized ? "1" : "0", bags, solved ? "1" : "0");
    }

    public static TowerTrial restore(String raw) {
        if (raw == null || raw.length() > 50) return story();
        String[] fields = raw.split("\\|", -1);
        if (fields.length != 8) return story();
        try {
            Room room = Room.valueOf(fields[0]);
            int key = Integer.parseInt(fields[2]);
            int scale = Integer.parseInt(fields[4]);
            String order = fields[3];
            String bags = fields[6];
            boolean solved = fields[7].equals("1");
            if (scale < 0 || scale >= SIZES.length || key < 0 || key >= 5
                    || !order.matches("[0-4]{0,5}") || order.chars().distinct().count() != order.length()
                    || !bags.matches("A?P?|PA") || (room == Room.CLEAR && !solved)) return story();
            boolean found = order.contains(String.valueOf(key));
            if (found != (room != Room.CHESTS || solved) || found && !order.endsWith(String.valueOf(key))) return story();
            return new TowerTrial(room, fields[1].equals("1"), key, order, scale, fields[5].equals("1"), bags, solved);
        } catch (IllegalArgumentException invalid) {
            return story();
        }
    }
}
