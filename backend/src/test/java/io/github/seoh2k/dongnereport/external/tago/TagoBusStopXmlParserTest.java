package io.github.seoh2k.dongnereport.external.tago;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

/** 응답 예는 공공데이터포털 명세의 항목 이름으로 만들었다. 정류장 이름은 실제가 아니다. */
class TagoBusStopXmlParserTest {

    private final TagoBusStopXmlParser parser = new TagoBusStopXmlParser();

    @Test
    void readsItems() {
        TagoBusStopXmlParser.Page page = parser.parse("""
                <response><header><resultCode>00</resultCode><resultMsg>OK</resultMsg></header>
                <body><items>
                  <item><citycode>31160</citycode><gpslati>37.3561</gpslati><gpslong>126.9471</gpslong>
                        <nodeid>GGB1</nodeid><nodenm>가 정류장</nodenm><nodeno>1</nodeno></item>
                  <item><citycode>31160</citycode><gpslati>37.357</gpslati><gpslong>126.948</gpslong>
                        <nodeid>GGB2</nodeid><nodenm>나 정류장</nodenm><nodeno>2</nodeno></item>
                </items><numOfRows>100</numOfRows><pageNo>1</pageNo><totalCount>2</totalCount></body></response>
                """);

        assertThat(page.totalCount()).isEqualTo(2);
        assertThat(page.items()).containsExactly(
                new RawBusStop("GGB1", "가 정류장", "31160", "37.3561", "126.9471"),
                new RawBusStop("GGB2", "나 정류장", "31160", "37.357", "126.948"));
    }

    @Test
    void emptyItemsIsEmptyPage() {
        TagoBusStopXmlParser.Page page = parser.parse("""
                <response><header><resultCode>00</resultCode><resultMsg>OK</resultMsg></header>
                <body><items/><numOfRows>100</numOfRows><pageNo>1</pageNo><totalCount>0</totalCount></body></response>
                """);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalCount()).isZero();
    }

    @Test
    void portalErrorEnvelopeIsError() {
        assertThatThrownBy(() -> parser.parse("""
                <OpenAPI_ServiceResponse><cmmMsgHeader><errMsg>SERVICE ERROR</errMsg>
                <returnAuthMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR</returnAuthMsg>
                <returnReasonCode>30</returnReasonCode></cmmMsgHeader></OpenAPI_ServiceResponse>
                """))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isFalse());
    }

    @Test
    void nonSuccessResultCodeIsRetryableError() {
        assertThatThrownBy(() -> parser.parse("""
                <response><header><resultCode>99</resultCode><resultMsg>ERROR</resultMsg></header></response>
                """))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isTrue());
    }

    @Test
    void nonXmlIsRetryableError() {
        assertThatThrownBy(() -> parser.parse("{\"response\":\"\"}"))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isTrue());
    }
}
