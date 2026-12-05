package net.ahmod.auctionhouse.economy;

public interface PlayerEconomy {

    double getBalance();

    void setBalance(double amount);

    default void add(double amount) {
        setBalance(getBalance() + amount);
    }

    /** @return true if the withdrawal succeeded (sufficient funds) */
    default boolean subtract(double amount) {
        if (getBalance() < amount) return false;
        setBalance(getBalance() - amount);
        return true;
    }
}
