package io.github.seoh2k.dongnereport.external.molit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

class MolitTradeXmlParserTest {

    private final MolitTradeXmlParser parser = new MolitTradeXmlParser();

    @Test
    void parsesTradesAndTotalCount() throws IOException {
        TradePage page = parser.parse(resource("/molit/trade-page.xml"));

        assertThat(page.totalCount()).isEqualTo(2);
        assertThat(page.items()).hasSize(2);
        RawTrade first = page.items().get(0);
        assertThat(first.aptSeq()).isEqualTo("41410-1322");
        assertThat(first.dealAmount()).isEqualTo("111,000");
        assertThat(first.aptDong()).isEmpty();
        assertThat(page.items().get(1).cancelType()).isEqualTo("O");
    }

    @Test
    void errorEnvelopeWithHttpErrorIsRetryable() {
        String body = """
                <OpenAPI_ServiceResponse><cmmMsgHeader>
                  <errMsg>HTTP_ERROR</errMsg><returnAuthMsg>HTTP 에러</returnAuthMsg>
                  <returnReasonCode>04</returnReasonCode>
                </cmmMsgHeader></OpenAPI_ServiceResponse>
                """;

        assertThatThrownBy(() -> parser.parse(body))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("HTTP_ERROR")
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isTrue());
    }

    @Test
    void unregisteredKeyIsNotRetryable() {
        String body = """
                <OpenAPI_ServiceResponse><cmmMsgHeader>
                  <errMsg>SERVICE_KEY_IS_NOT_REGISTERED_ERROR</errMsg>
                  <returnReasonCode>30</returnReasonCode>
                </cmmMsgHeader></OpenAPI_ServiceResponse>
                """;

        assertThatThrownBy(() -> parser.parse(body))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(e -> assertThat(((ExternalApiException) e).isRetryable()).isFalse());
    }

    @Test
    void failedResultCodeIsRejected() {
        String body = "<response><header><resultCode>03</resultCode><resultMsg>NO_DATA</resultMsg></header></response>";

        assertThatThrownBy(() -> parser.parse(body)).isInstanceOf(ExternalApiException.class);
    }

    @Test
    void doctypeIsRejectedToPreventXxe() {
        String body = """
                <?xml version="1.0"?>
                <!DOCTYPE response [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
                <response><header><resultCode>000</resultCode></header><body>&xxe;</body></response>
                """;

        assertThatThrownBy(() -> parser.parse(body))
                .isInstanceOf(ExternalApiException.class)
                .hasMessageContaining("XML");
    }

    private String resource(String path) throws IOException {
        try (InputStream in = getClass().getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
