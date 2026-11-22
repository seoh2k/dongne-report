package io.github.seoh2k.dongnereport.trade;

/** 거래 한 건의 값이 비어 있거나 형식이 잘못되어 저장할 수 없을 때 */
public class InvalidTradeException extends RuntimeException {

    public InvalidTradeException(String message) {
        super(message);
    }
}
