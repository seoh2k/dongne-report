package io.github.seoh2k.dongnereport.external.tago;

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
 * TAGO 좌표기반근접정류소 조회의 XML 응답을 읽는다.
 * JSON 대신 XML을 쓴다. JSON은 결과가 한 건이면 item이 배열이 아니라 객체로, 없으면 빈 문자열로 오는 식이라
 * 형식이 흔들린다(조사 때 body가 문자열로 온 적도 있다). XML은 item 요소를 세기만 하면 된다.
 * 오류 처리 규칙은 실거래 API(MolitTradeXmlParser)와 같다.
 */
@Component
public class TagoBusStopXmlParser {

    private static final Set<String> SUCCESS_CODES = Set.of("00", "000");
    /** 공공데이터포털 공통 오류 코드 중 다시 시도할 만한 것: 애플리케이션 오류, HTTP 오류, 알 수 없는 오류 */
    private static final Set<String> RETRYABLE_REASON_CODES = Set.of("1", "01", "4", "04", "99");

    public Page parse(String body) {
        if (body == null || body.isBlank()) {
            throw new ExternalApiException("버스정류장 API 응답 본문이 비어 있음", true);
        }
        Element root = readXml(body).getDocumentElement();

        if ("OpenAPI_ServiceResponse".equals(root.getTagName())) {
            String reasonCode = text(root, "returnReasonCode");
            throw new ExternalApiException(
                    "버스정류장 API 오류: " + text(root, "errMsg") + " (코드 " + reasonCode + ")",
                    RETRYABLE_REASON_CODES.contains(reasonCode));
        }
        if (!"response".equals(root.getTagName())) {
            throw new ExternalApiException("버스정류장 API 응답 형식이 예상과 다름: " + root.getTagName(), true);
        }
        String resultCode = text(root, "resultCode");
        if (!SUCCESS_CODES.contains(resultCode)) {
            throw new ExternalApiException(
                    "버스정류장 API 결과 코드 오류: " + resultCode + " " + text(root, "resultMsg"), true);
        }

        NodeList itemNodes = root.getElementsByTagName("item");
        List<RawBusStop> items = new ArrayList<>(itemNodes.getLength());
        for (int i = 0; i < itemNodes.getLength(); i++) {
            Element item = (Element) itemNodes.item(i);
            items.add(new RawBusStop(
                    text(item, "nodeid"),
                    text(item, "nodenm"),
                    text(item, "citycode"),
                    text(item, "gpslati"),
                    text(item, "gpslong")));
        }
        return new Page(totalCount(text(root, "totalCount"), items.size()), items);
    }

    private static int totalCount(String value, int fallback) {
        if (value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new ExternalApiException("버스정류장 API totalCount 값이 숫자가 아님: " + value, true);
        }
    }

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
            throw new ExternalApiException("버스정류장 API 응답이 올바른 XML이 아님", true);
        }
    }

    public record Page(int totalCount, List<RawBusStop> items) {
    }
}
