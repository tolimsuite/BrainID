package cn.tolim.brainid.communal.idempotent.contract;

public class IdempotentException extends RuntimeException {

    public IdempotentException(String message) {
        super(message);
    }
}
