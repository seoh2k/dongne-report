package io.github.seoh2k.dongnereport.common;

/** 요청한 대상이 없을 때. 404 오류로 응답하고 메시지를 그대로 보여준다. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
