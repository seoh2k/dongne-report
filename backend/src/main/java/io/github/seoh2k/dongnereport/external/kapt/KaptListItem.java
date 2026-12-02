package io.github.seoh2k.dongnereport.external.kapt;

/**
 * 단지 목록의 한 줄. 값은 응답 그대로이며 검사는 수집 작업이 한다.
 *
 * @param bjdCode 법정동 코드 10자리
 */
public record KaptListItem(String kaptCode, String name, String bjdCode) {
}
