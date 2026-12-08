package vending;

/**
 * The vending machine: takes the price and the paid amount and returns the
 * change using whichever ChangeMaker it was given (greedy or DP).
 */
public class VendingMachine {

    private final ChangeMaker changeMaker;
    private static int machinesInstalled = 0;   // static member: count machines

    public VendingMachine() {
        this(new DPChangeMaker(new CoinSystem()));
    }

    public VendingMachine(ChangeMaker changeMaker) {
        if (changeMaker == null) {
            throw new IllegalArgumentException("A change maker is required.");
        }
        this.changeMaker = changeMaker;
        machinesInstalled++;
    }

    public static int getMachinesInstalled() {
        return machinesInstalled;
    }

    public ChangeMaker getChangeMaker() {
        return changeMaker;
    }

    /**
     * Sells a snack. Prices and payments are in piasters.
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
        return changeMaker.makeChange(paid - price);
    }
}
