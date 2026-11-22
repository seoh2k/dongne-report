package io.github.seoh2k.dongnereport.common;

/** 사용자의 요청 값이 규칙에 맞지 않을 때. 400 오류로 응답하고 메시지를 그대로 보여준다. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
