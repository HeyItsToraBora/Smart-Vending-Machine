package vending;

/**
 * The vending machine: takes the price and the paid amount and returns the
 * change using whichever ChangeMaker it was given (greedy or DP).
 *
 * If the machine has a CoinStock (limited coins), the change is taken out of
 * the stock after every sale. When the change cannot be paid with the coins
 * left, the sale is refused and the machine shows EXACT_CHANGE_ONLY.
 */
public class VendingMachine {

    public static final String EXACT_CHANGE_ONLY = "EXACT CHANGE ONLY";

    private final ChangeMaker changeMaker;
    private final CoinStock stock;              // null = unlimited coins
    private static int machinesInstalled = 0;   // static member: count machines

    public VendingMachine() {
        this(new DPChangeMaker(new CoinSystem()));
    }

    /** Machine with unlimited coins. */
    public VendingMachine(ChangeMaker changeMaker) {
        this(changeMaker, null);
    }

    /** Machine with a limited coin stock (uses DP that respects the stock). */
    public VendingMachine(CoinStock stock) {
        this(new LimitedStockDPChangeMaker(stock), stock);
    }

    private VendingMachine(ChangeMaker changeMaker, CoinStock stock) {
        if (changeMaker == null) {
            throw new IllegalArgumentException("A change maker is required.");
        }
        this.changeMaker = changeMaker;
        this.stock = stock;
        machinesInstalled++;
    }

    public static int getMachinesInstalled() {
        return machinesInstalled;
    }

    public ChangeMaker getChangeMaker() {
        return changeMaker;
    }

    /** The coin stock, or null when the machine has unlimited coins. */
    public CoinStock getStock() {
        return stock;
    }

    public boolean hasLimitedStock() {
        return stock != null;
    }

    /**
     * Sells a snack. Prices and payments are in piasters.
     * If the returned result is not found, the sale did not happen: the
     * customer gets the money back and the machine shows EXACT_CHANGE_ONLY.
     * @throws IllegalArgumentException if the payment is not enough.
     */
    public ChangeResult sell(int price, int paid) {
        if (price < 0 || paid < 0) {
            throw new IllegalArgumentException("Price and payment must be non-negative.");
        }
        if (paid < price) {
            throw new IllegalArgumentException("Not enough money: paid " + Money.format(paid)
                    + " but price is " + Money.format(price) + ".");
        }
        ChangeResult change = changeMaker.makeChange(paid - price);
        if (change.isFound() && stock != null) {
            stock.remove(change);
        }
        return change;
    }

    /** The message the machine shows after a sale. */
    public static String message(ChangeResult change) {
        if (!change.isFound()) {
            return EXACT_CHANGE_ONLY;
        }
        return change.getAmount() == 0 ? "THANK YOU" : "CHANGE: " + change.breakdown();
    }
}
