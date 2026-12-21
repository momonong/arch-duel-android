package me.momonong.archduel.engine;

/** A five-session synthetic market. Orders open and liquidate on the same day.
 * A run owns its price sequence. Old saves always replay the original schedules. */
public record PortFund(int week, String orders, boolean reviewing, boolean assisted, boolean legacy) {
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
    private static final int LAST_WEEK = 999_999;

    // The first week teaches the rules. New weeks rotate between one storm,
    // persistent wind, and two storms separated by a tighter shipping window.
    public boolean challenge() { return !legacy && week > 0; }
    private int stormDay() { return (3 * ((week - 1) % DAYS) + 3 + (week - 1) / DAYS) % DAYS; }
    private boolean storm(int day) {
        return day == stormDay() || (week % 3 == 0 && day == (stormDay() + 2) % DAYS);
    }
    private int draw(int day, int bound, int salt) {
        return new java.util.Random(1091L * week + 104729L * day + salt).nextInt(bound);
    }
    private int movement(int day) {
        if (!challenge()) return CHANGES[week][day];
        if (week == 1 && day == 0) return -12;
        if (storm(day)) return draw(day, 35, 883) - 26;
        return draw(day, 8, 133) - 1;
    }
    private int limit(int day) {
        if (!challenge()) return DOWNSIDE[week][day];
        if (week == 1 && day == 0) return 24;
        // After an earlier storm, even a complete loss cannot exceed today's price.
        if (storm(day)) return Math.min(price(day), 72 + draw(day, 9, 43));
        if (week % 3 == 2) return 19 + draw(day, 5, 107);
        if (week % 3 == 0 && day == (stormDay() + 1) % DAYS) return 31 + draw(day, 6, 307);
        return 5 + draw(day, 7, 719);
    }

    public record Quote(int units, int debit, int fees, int floor, boolean affordable) {
        public boolean safe() { return floor >= RESERVE; }
        public int shortfall() { return Math.max(0, RESERVE - floor); }
    }
    public record Trade(int day, int open, int close, int downside, int before, Quote quote) {
        public boolean safe() { return quote.safe(); }
        public int units() { return quote.units(); }
        public int net() { return (close - open) * units() - quote.fees(); }
        public int after() { return before + net(); }
    }

    public static PortFund start(int week) {
        if (week < 0 || week > LAST_WEEK) throw new IllegalArgumentException("week out of range");
        return new PortFund(week, "", false, false, false);
    }
    public PortFund help() {
        return reviewing || done() || assisted ? this : new PortFund(week, orders, false, true, legacy);
    }
    public PortFund retry() { return new PortFund(week, "", false, true, legacy); }
    public boolean independent() { return challenge() && !assisted && success(); }
    public int maxSafeUnits() {
        for (int n = MAX_UNITS; n >= 0; n--) {
            Quote q = preview(n);
            if (q.safe() && q.affordable()) return n;
        }
        return -1;
    }
    /** Compare against the reserve boundary only after the order has been settled. */
    public int comparisonUnits() {
        if (!reviewing) return -1;
        int ceiling = maxSafeUnits();
        if (ceiling < 0) return 0;
        if (receipt().units() != ceiling) return ceiling;
        if (ceiling < MAX_UNITS && preview(ceiling + 1).affordable()) return ceiling + 1;
        return Math.max(0, ceiling - 1);
    }
    public boolean done() { return orders.length() == DAYS && !reviewing; }
    public int day() { return Math.min(DAYS - 1, orders.length() - (reviewing ? 1 : 0)); }
    private int price(int day) {
        int price = 100;
        for (int i = 0; i < day; i++) price += movement(i);
        return price;
    }
    public int opening() { return price(day()); }
    public int downside() { return limit(day()); }
    private int cashAt(int day) {
        int balance = CAPITAL;
        for (int i = 0; i < day; i++) balance += (orders.charAt(i) - '0') * (movement(i) - ROUND_TRIP);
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
        int worst = cashAt(day) - units * (limit(day) + ROUND_TRIP);
        return new Quote(units, debit, ROUND_TRIP * units, worst, debit <= cashAt(day));
    }
    public Quote preview(int units) { return quote(day(), units); }
    private Trade simulated(int i, int units) {
        return new Trade(i, price(i), price(i + 1), limit(i), cashAt(i), quote(i, units));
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
        return new PortFund(week, orders + units, true, assisted, legacy);
    }
    public PortFund next() { return reviewing ? new PortFund(week, orders, false, assisted, legacy) : this; }
    public PortFund changeWeek() { return start(week == LAST_WEEK ? 1 : week + 1); }
    public String encode() {
        String state = week + "," + orders + "," + (reviewing ? 1 : 0);
        return legacy ? state : "P," + state + "," + (assisted ? 1 : 0);
    }
    public static PortFund restore(String save) {
        if (save == null || save.length() > 19) return start(0);
        boolean legacy = save.matches("[0-5],[0-6]{0,5},[01]");
        if (!legacy && !save.matches("P,[0-9]{1,6},[0-6]{0,5},[01],[01]")) return start(0);
        String[] fields = (legacy ? save : save.substring(2)).split(",");
        int week = Integer.parseInt(fields[0]);
        PortFund run = new PortFund(week, "", false, legacy || fields[3].equals("1"), legacy);
        for (char c : fields[1].toCharArray()) run = run.next().lock(c - '0');
        if (fields[2].equals("0")) run = run.next();
        return save.equals(run.encode()) ? run : start(0);
    }
}
