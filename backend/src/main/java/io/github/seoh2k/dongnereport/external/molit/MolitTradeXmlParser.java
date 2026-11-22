package io.github.seoh2k.dongnereport.external.molit;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import io.github.seoh2k.dongnereport.external.ExternalApiException;

/**
 * 실거래 API의 XML 응답을 읽는다.
 * 공공데이터포털은 HTTP 200으로 오류 본문을 보내기도 하므로 본문의 결과 코드를 반드시 확인한다.
 */
@Component
public class MolitTradeXmlParser {

    private static final Set<String> SUCCESS_CODES = Set.of("000", "00");

    /** 공공데이터포털 공통 오류 코드 중 다시 시도할 만한 것: 애플리케이션 오류, HTTP 오류, 알 수 없는 오류 */
    private static final Set<String> RETRYABLE_REASON_CODES = Set.of("1", "01", "4", "04", "99");

    public TradePage parse(String body) {
        if (body == null || body.isBlank()) {
            throw new ExternalApiException("실거래 API 응답 본문이 비어 있음", true);
        }
        Element root = readXml(body).getDocumentElement();

        if ("OpenAPI_ServiceResponse".equals(root.getTagName())) {
            String errMsg = text(root, "errMsg");
            String reasonCode = text(root, "returnReasonCode");
            throw new ExternalApiException(
                    "실거래 API 오류: " + errMsg + " (코드 " + reasonCode + ")",
                    RETRYABLE_REASON_CODES.contains(reasonCode));
        }
        if (!"response".equals(root.getTagName())) {
            throw new ExternalApiException("실거래 API 응답 형식이 예상과 다름: " + root.getTagName(), true);
        }

        String resultCode = text(root, "resultCode");
        if (!SUCCESS_CODES.contains(resultCode)) {
            throw new ExternalApiException(
                    "실거래 API 결과 코드 오류: " + resultCode + " " + text(root, "resultMsg"), true);
        }

        NodeList itemNodes = root.getElementsByTagName("item");
        List<RawTrade> items = new ArrayList<>(itemNodes.getLength());
        for (int i = 0; i < itemNodes.getLength(); i++) {
            items.add(toRawTrade((Element) itemNodes.item(i)));
        }
        return new TradePage(parseTotalCount(text(root, "totalCount"), items.size()), items);
    }

    private RawTrade toRawTrade(Element item) {
        return new RawTrade(
                text(item, "aptSeq"),
                text(item, "aptNm"),
                text(item, "sggCd"),
                text(item, "umdNm"),
                text(item, "jibun"),
                text(item, "roadNm"),
                text(item, "roadNmBonbun"),
                text(item, "roadNmBubun"),
                text(item, "buildYear"),
                text(item, "dealYear"),
                text(item, "dealMonth"),
                text(item, "dealDay"),
                text(item, "dealAmount"),
                text(item, "excluUseAr"),
                text(item, "floor"),
                text(item, "aptDong"),
                text(item, "cdealType"));
    }

    private int parseTotalCount(String value, int fallback) {
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ExternalApiException("실거래 API totalCount 값이 숫자가 아님: " + value, true);
        }
    }

    /** 해당 이름의 첫 하위 요소 텍스트. 없으면 빈 문자열 */
    private static String text(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return "";
        }
        Node node = nodes.item(0);
        return node.getTextContent() == null ? "" : node.getTextContent().trim();
    }

    private static Document readXml(String body) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            // 외부 엔티티(XXE) 공격을 막는다.
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            return builder.parse(new InputSource(new StringReader(body)));
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException("XML 파서 설정 실패", e);
        } catch (SAXException | IOException e) {
            throw new ExternalApiException("실거래 API 응답이 올바른 XML이 아님", true);
        }
    }
}
