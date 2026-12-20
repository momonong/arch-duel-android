package me.momonong.archduel.engine;

/** A five-session synthetic market. Orders open and liquidate on the same day.
 * Only the scenario, signed orders and unacknowledged close are stored. */
public record PortFund(int week, String orders, boolean reviewing) {
    public static final int CAPITAL = 1000, RESERVE = 900, QUOTA = 10, DAYS = 5, MAX_UNITS = 6;
    private static final int ROUND_TRIP = 2;
    private static final int[][] CHANGES = {
        {15, -8, 6, -25, 11}, {-12, 10, 2, 16, -5}, {8, -6, -5, 17, 4}, {-8, 6, 12, -5, -3},
        {4, 15, -4, -12, 8}, {20, -9, -2, 10, 6}
    };
    private static final int[][] DOWNSIDE = {
        {24,10,6,32,6}, {24,10,6,32,6}, {12,24,8,18,45},
        {14,10,18,6,14}, {20,22,6,15,10}, {24,10,8,20,8}
    };
    public static final int WEEKS = CHANGES.length;

    public record Quote(int units, int debit, int fees, int floor, boolean affordable) {
        public boolean safe() { return floor >= RESERVE; }
    }
    public record Trade(int day, int open, int close, int downside, int before, Quote quote) {
        public boolean safe() { return quote.safe(); }
        public int units() { return quote.units(); }
        public int net() { return (close - open) * units() - quote.fees(); }
        public int after() { return before + net(); }
    }

    public static PortFund start(int week) { return new PortFund(week, "", false); }
    public boolean done() { return orders.length() == DAYS && !reviewing; }
    public int day() { return Math.min(DAYS - 1, orders.length() - (reviewing ? 1 : 0)); }
    private int price(int day) {
        int price = 100;
        for (int i = 0; i < day; i++) price += CHANGES[week][i];
        return price;
    }
    public int opening() { return price(day()); }
    public int downside() { return DOWNSIDE[week][day()]; }
    private int cashAt(int day) {
        int balance = CAPITAL;
        for (int i = 0; i < day; i++) balance += (orders.charAt(i) - '0') * (CHANGES[week][i] - ROUND_TRIP);
        return balance;
    }
    public int cash() { return cashAt(orders.length()); }
    public int riskBudget() { return Math.max(0, cash() - RESERVE); }
    public int volume() {
        int n = 0;
        for (int i = 0; i < orders.length(); i++) n += orders.charAt(i) - '0';
        return n;
    }
    private Quote quote(int day, int units) {
        if (units < 0 || units > MAX_UNITS) throw new IllegalArgumentException("invalid position");
        int debit = units * (price(day) + 1);
        int worst = cashAt(day) - units * (DOWNSIDE[week][day] + ROUND_TRIP);
        return new Quote(units, debit, ROUND_TRIP * units, worst, debit <= cashAt(day));
    }
    public Quote preview(int units) { return quote(day(), units); }
    private Trade simulated(int i, int units) {
        return new Trade(i, price(i), price(i + 1), DOWNSIDE[week][i], cashAt(i), quote(i, units));
    }
    public Trade trade(int i) {
        if (i < 0 || i >= orders.length()) throw new IllegalArgumentException("day still sealed");
        return simulated(i, orders.charAt(i) - '0');
    }
    public Trade receipt() { return reviewing ? trade(day()) : null; }
    public Trade compare(int units) {
        if (!reviewing || !preview(units).affordable()) return null;
        return simulated(day(), units);
    }
    public int breaches() {
        int count = 0;
        for (int i = 0; i < orders.length(); i++) if (!trade(i).safe()) count++;
        return count;
    }
    public boolean success() { return done() && volume() >= QUOTA && breaches() == 0; }
    public PortFund lock(int units) {
        if (reviewing || done() || units < 0 || units > MAX_UNITS || !preview(units).affordable()) return this;
        return new PortFund(week, orders + units, true);
    }
    public PortFund next() { return reviewing ? new PortFund(week, orders, false) : this; }
    public PortFund changeWeek() { return start((week + 1) % WEEKS); }
    public String encode() { return week + "," + orders + "," + (reviewing ? 1 : 0); }
    public static PortFund restore(String save) {
        if (save == null || !save.matches("[0-9],[0-6]{0,5},[01]")) return start(0);
        int week = save.charAt(0) - '0';
        if (week >= WEEKS) return start(0);
        PortFund run = start(week);
        for (int i = 2; i < save.length() - 2; i++) {
            run = run.next().lock(save.charAt(i) - '0');
        }
        if (save.endsWith("0")) run = run.next();
        return save.equals(run.encode()) ? run : start(0);
    }
}
