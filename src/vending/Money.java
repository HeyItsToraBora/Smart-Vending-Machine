package vending;

/** Small helper for showing piasters as EGP (100 piasters = 1 EGP). */
public final class Money {

    private Money() {
    }

    public static String format(int piasters) {
        return String.format("%d.%02d EGP", piasters / 100, piasters % 100);
    }
}
