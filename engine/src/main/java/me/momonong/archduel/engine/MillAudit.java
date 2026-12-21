package me.momonong.archduel.engine;

import java.util.Random;
import me.momonong.archduel.engine.FlowerMill.Item;
import me.momonong.archduel.engine.FlowerMill.Lens;

/** A new packing order. Old examples agreed on all three readings (low → A, high → B).
 * Two different parcels now break those correlations. A receipt locks both decisions. */
public record MillAudit(int id, Lens lens, int flagged, boolean submitted) {
    public static final int SIZE = 3;
    private static final int LAST = 999_999;
    private static final Lens[] SENSORS = {Lens.BOX, Lens.LENGTH, Lens.WEIGHT};

    public static MillAudit start() { return new MillAudit(1, null, -1, false); }
    public MillAudit next() {
        return submitted ? new MillAudit(id == LAST ? 2 : id + 1, null, -1, false) : this;
    }
    private int rule() {
        // Neighbouring orders never depend on the same property.
        return switch (id % 6) {
            case 1, 3 -> 0;
            case 2, 5 -> 2;
            default -> 1;
        };
    }
    public Lens order() { return SENSORS[rule()]; }
    public Lens oldLens() { return SENSORS[(rule() + 1 + new Random(81913L * id).nextInt(2)) % 3]; }

    public Item parcel(int i) {
        Random r = new Random(id * 131071L);
        int first = r.nextInt(SIZE), second = (first + 1 + r.nextInt(2)) % SIZE;
        int label = (i == r.nextInt(SIZE) ? 1 : 0) ^ r.nextInt(2);
        int[] readings = {label, label, label};
        if (i == first) readings[(rule() + 1) % 3] ^= 1;
        if (i == second) readings[(rule() + 2) % 3] ^= 1;
        return new Item(label, readings[0], readings[1], readings[2]);
    }
    public int wrongParcel() {
        for (int i = 0; i < SIZE; i++) if (parcel(i).reading(oldLens(), true) != parcel(i).label()) return i;
        throw new IllegalStateException("missing conflicting parcel");
    }
    public int hits(Lens sensor) {
        int result = 0;
        for (int i = 0; i < SIZE; i++) {
            Item item = parcel(i);
            if (item.reading(sensor, true) == item.label()) result++;
        }
        return result;
    }
    public MillAudit fit(Lens sensor) {
        return submitted || sensor == null ? this : new MillAudit(id, sensor, flagged, false);
    }
    public MillAudit flag(int index) {
        return submitted || index < 0 || index >= SIZE ? this : new MillAudit(id, lens, index, false);
    }
    public boolean ready() { return lens != null && flagged >= 0; }
    public MillAudit submit() { return ready() ? new MillAudit(id, lens, flagged, true) : this; }
    public boolean independent() { return submitted && flagged == wrongParcel() && hits(lens) == SIZE; }
    public String encode() {
        return "A," + id + "," + (lens == null ? "-" : lens.name()) + "," + flagged + "," + (submitted ? 1 : 0);
    }
    public static MillAudit restore(String save) {
        if (save == null || save.length() > 32) return start();
        String[] f = save.split(",", -1);
        if (f.length != 5) return start();
        try {
            MillAudit a = new MillAudit(Integer.parseInt(f[1]), f[2].equals("-") ? null : Lens.valueOf(f[2]),
                    Integer.parseInt(f[3]), f[4].equals("1"));
            if (a.id < 1 || a.id > LAST || a.flagged < -1 || a.flagged >= SIZE
                    || (a.submitted && !a.ready()) || !save.equals(a.encode())) return start();
            return a;
        } catch (IllegalArgumentException badSave) {
            return start();
        }
    }
}
