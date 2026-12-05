/*
 * Decompiled with CFR 0.152.
 */
package bms.bookshop;

public final class Checkout {
    public static Result run(int n, Transaction transaction) {
        if (n <= 0) {
            throw new IllegalArgumentException("Nonpositive price");
        }
        if (!transaction.hasSpace()) {
            return Result.FULL;
        }
        if (!transaction.debit()) {
            return Result.INSUFFICIENT;
        }
        try {
            transaction.deliver();
            return Result.SUCCESS;
        }
        catch (RuntimeException runtimeException) {
            transaction.rollbackDelivery();
            transaction.refund();
            return Result.REFUNDED;
        }
    }

    public static interface Transaction {
        public boolean hasSpace();

        public boolean debit();

        public void deliver();

        public void rollbackDelivery();

        public void refund();
    }

    public static enum Result {
        SUCCESS,
        FULL,
        INSUFFICIENT,
        REFUNDED;

    }
}

