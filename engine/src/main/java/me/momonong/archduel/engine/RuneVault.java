package me.momonong.archduel.engine;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Each lookup reads only earlier positions. Replaying the same map reconstructs
 * the tablet from its prefix, so a save cannot reveal any later stones. */
public record RuneVault(int map, Stage stage, int first, int second, int cursor, int lastMiss, int mistakes) {
    public enum Stage { PAIR, RACE, DARK, SLATE, READY, OPEN, CARGO, PICKUP, CLEAR }
    public static final int LIMIT = 150, STONES = 100, PRACTICE = 4;
    private static final int MAPS = 6;
    private static final int[][] CARGO = {
        {8,6,9,5,6}, {4,5,6,9,8}, {9,4,6,7,5},
        {5,3,8,6,4}, {6,7,3,4,9}, {3,4,5,6,6}
    };
    public static RuneVault start() { return room(0); }
    private static RuneVault room(int map) { return new RuneVault(map, Stage.PAIR, -1, -1, 0, 0, 0); }
    public RuneVault replay() { return room((map + 1) % MAPS); }
    public boolean cargo() { return stage == Stage.CARGO || stage == Stage.PICKUP || stage == Stage.CLEAR; }
    public int target() { return cargo() ? 12 : 10; }
    public int[] values() {
        if (cargo()) return CARGO[map].clone();
        Random random = new Random(700L + map);
        if (stage == Stage.PAIR || stage == Stage.RACE) {
            int[] stones = {4, 1, 6, 2, 7};
            if (map > 0) for (int i = stones.length - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                int temp = stones[j]; stones[j] = stones[i]; stones[i] = temp;
            }
            return stones;
        }
        return cavern();
    }
    private int[] cavern() {
        Random random = new Random(700L + map);
        int[] stones = new int[STONES];
        for (int i = 0; i < STONES; i++) stones[i] = 1 + random.nextInt(4);
        if (map == 0) { stones[0] = 2; stones[2] = 1; stones[3] = 3; }
        // Two fives are the sole solution. The first one is never in slot zero.
        stones[1 + map % 3] = 5;
        stones[STONES - 1 - map] = 5;
        return stones;
    }
    public int current() { return values()[cursor]; }
    public int sum() {
        if (first < 0 || second < 0) return -1;
        int[] items = values();
        return items[first] + items[second];
    }
    private int penalty() { return Math.min(999, mistakes + 1); }
    public RuneVault pick(int index) {
        if (stage != Stage.PAIR || index < 0 || index >= values().length) return this;
        if (first < 0 || second >= 0 || first == index) {
            int chosen = second < 0 && first == index ? -1 : index;
            return new RuneVault(map, stage, chosen, -1, 0, 0, mistakes);
        }
        int[] stones = values();
        boolean match = stones[first] + stones[index] == target();
        return new RuneVault(map, match ? Stage.RACE : stage, first, index, 0, 0, match ? mistakes : penalty());
    }

    private Map<Integer, Integer> tablet(int[] items) {
        Map<Integer, Integer> prior = new HashMap<>();
        for (int i = 0; i < cursor; i++) prior.put(items[i], i);
        return prior;
    }
    public int noted(int value) { return tablet(values()).getOrDefault(value, -1); }
    public RuneVault ask(int key) {
        if ((stage != Stage.SLATE && stage != Stage.CARGO) || key < 1 || key > 9) return this;
        int[] items = values();
        if (key + items[cursor] != target()) return new RuneVault(map, stage, -1, -1, cursor, key, penalty());
        Integer match = tablet(items).get(key);
        if (match != null) {
            if (cargo()) return new RuneVault(map, Stage.PICKUP, -1, -1, cursor, 0, mistakes);
            return new RuneVault(map, Stage.OPEN, match, cursor, cursor, 0, mistakes);
        }
        Stage next = !cargo() && cursor + 1 == PRACTICE ? Stage.READY : stage;
        return new RuneVault(map, next, -1, -1, cursor + 1, 0, mistakes);
    }
    // The lift accepts positions. A matching weight alone cannot identify a second box.
    public RuneVault load(int index) {
        if (stage != Stage.PICKUP || index < 0 || index > cursor) return this;
        if (index == cursor || values()[index] + current() != target())
            return new RuneVault(map, stage, -1, -1, cursor, index + 1, penalty());
        return new RuneVault(map, Stage.CLEAR, index, cursor, cursor, 0, mistakes);
    }

    private RuneVault race() {
        int[] items = cavern();
        int checks = 0;
        for (int i = 0; i < items.length; i++) {
            for (int j = i + 1; j < items.length; j++) {
                if (items[i] + items[j] == target()) return new RuneVault(map, Stage.OPEN, i, j, j, 0, mistakes);
                if (++checks == LIMIT) return new RuneVault(map, Stage.DARK, -1, -1, 0, 0, mistakes);
            }
        }
        throw new IllegalStateException("missing pair");
    }
    private RuneVault scan() {
        int[] items = values();
        Map<Integer, Integer> prior = tablet(items);
        for (int i = cursor; i < items.length; i++) {
            Integer old = prior.get(target() - items[i]);
            if (old != null) return new RuneVault(map, Stage.OPEN, old, i, i, 0, mistakes);
            prior.put(items[i], i);
        }
        throw new IllegalStateException("missing pair");
    }
    public int burned() {
        return switch (stage) {
            case DARK -> LIMIT;
            case OPEN, CLEAR -> second + 1;
            default -> cursor;
        };
    }
    public RuneVault advance() {
        return switch (stage) {
            case RACE -> race();
            case DARK -> new RuneVault(map, Stage.SLATE, -1, -1, 0, 0, mistakes);
            case READY -> scan();
            case OPEN -> new RuneVault(map, Stage.CARGO, -1, -1, 0, 0, mistakes);
            default -> this;
        };
    }
    public String encode() {
        return map + "," + stage.name() + "," + first + "," + second + "," + cursor + "," + lastMiss + "," + mistakes;
    }
    public static RuneVault restore(String save) {
        if (save == null || save.length() > 40) return start();
        String[] f = save.split(",", -1);
        if (f.length != 7) return start();
        try {
            RuneVault r = new RuneVault(Integer.parseInt(f[0]), Stage.valueOf(f[1]), Integer.parseInt(f[2]),
                    Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5]), Integer.parseInt(f[6]));
            if (r.map < 0 || r.map >= MAPS || r.mistakes < 0 || r.mistakes > 999 || !save.equals(r.encode())) return start();
            int n = r.values().length;
            if (r.first < -1 || r.first >= n || r.second < -1 || r.second >= n || r.cursor < 0 || r.cursor >= n
                    || r.lastMiss < 0 || r.lastMiss > 9 || (r.second >= 0 && (r.first < 0 || r.first == r.second))) return start();
            boolean valid = switch (r.stage) {
                case PAIR -> r.cursor == 0 && r.sum() != 10;
                case RACE -> r.cursor == 0 && r.sum() == 10;
                case DARK -> r.cursor == 0 && r.first < 0;
                case SLATE -> r.cursor < PRACTICE && r.first < 0;
                case READY -> r.cursor == PRACTICE && r.first < 0;
                case CARGO -> r.first < 0;
                case PICKUP -> r.first < 0 && r.noted(r.target() - r.current()) >= 0
                        && r.lastMiss <= r.cursor + 1;
                case OPEN, CLEAR -> r.first < r.second && r.second == r.cursor && r.sum() == r.target();
            };
            return valid ? r : start();
        } catch (IllegalArgumentException badSave) {
            return start();
        }
    }
}
