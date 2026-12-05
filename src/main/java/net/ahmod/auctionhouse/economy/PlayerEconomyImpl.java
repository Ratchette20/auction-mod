package net.ahmod.auctionhouse.economy;

public class PlayerEconomyImpl implements PlayerEconomy {

    public static final double STARTING_BALANCE = 1000.0;

    private double balance = STARTING_BALANCE;

    @Override
    public double getBalance() {
        return balance;
    }

    @Override
    public void setBalance(double amount) {
        this.balance = Math.max(0, Math.round(amount * 100.0) / 100.0);
    }
}
