package bms.bookshop;
/** Shared checkout logic used by the live shop and deterministic safety tests. */
public final class Checkout {
  public enum Result { SUCCESS,FULL,INSUFFICIENT,REFUNDED }
  public interface Transaction {boolean hasSpace();boolean debit();void deliver();void rollbackDelivery();void refund();}
  public static Result run(int price,Transaction tx){
    if(price<=0)throw new IllegalArgumentException("Nonpositive price");
    if(!tx.hasSpace())return Result.FULL;
    if(!tx.debit())return Result.INSUFFICIENT;
    try{tx.deliver();return Result.SUCCESS;}
    catch(RuntimeException ex){tx.rollbackDelivery();tx.refund();return Result.REFUNDED;}
  }
}
