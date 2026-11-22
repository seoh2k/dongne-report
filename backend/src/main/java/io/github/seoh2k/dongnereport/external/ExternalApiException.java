package io.github.seoh2k.dongnereport.external;

/**
 * 외부 API 호출이 실패했을 때 던진다.
 * 메시지에는 요청 주소나 인증키를 넣지 않는다.
 */
public class ExternalApiException extends RuntimeException {

    private final boolean retryable;

    public ExternalApiException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    /** 잠시 뒤 다시 시도하면 성공할 수 있는 오류인지 */
    public boolean isRetryable() {
        return retryable;
    }
}
