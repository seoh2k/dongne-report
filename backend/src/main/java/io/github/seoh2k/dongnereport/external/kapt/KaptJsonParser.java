package io.github.seoh2k.dongnereport.external.kapt;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import io.github.seoh2k.dongnereport.external.ExternalApiException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * K-apt API의 JSON 응답을 읽는다.
 * 공공데이터포털은 HTTP 200으로 오류 본문을 보내기도 하고, 게이트웨이 오류는 XML이나 JSON의 OpenAPI_ServiceResponse로 온다.
 * 그래서 본문의 결과 코드를 반드시 확인한다.
 */
@Component
public class KaptJsonParser {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final Set<String> SUCCESS_CODES = Set.of("00", "000");
    /**
     * 공공데이터포털 공통 오류 코드 중 다시 시도할 만한 것: 애플리케이션 오류, HTTP 오류, 시간 초과, 알 수 없는 오류.
     * 단지 목록 API는 2026-12-02 호출에서 "01"이 아니라 "1"로 보냈다.
     */
    private static final Set<String> RETRYABLE_CODES = Set.of("1", "01", "4", "04", "5", "05", "99");
    private static final Pattern XML_REASON = Pattern.compile("<returnReasonCode>\\s*(\\d+)\\s*</returnReasonCode>");
    private static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    /** 단지 목록 한 쪽 */
    public record ListPage(int totalCount, List<KaptListItem> items) {
    }

    public ListPage parseList(String body) {
        JsonNode bodyNode = readBody(body);
        List<KaptListItem> items = new ArrayList<>();
        for (JsonNode item : asList(bodyNode.path("items"))) {
            items.add(new KaptListItem(text(item, "kaptCode"), text(item, "kaptName"), text(item, "bjdCode")));
        }
        Integer total = integer(bodyNode, "totalCount");
        return new ListPage(total == null ? items.size() : total, items);
    }

    /**
     * 기본 정보와 상세 정보를 합친다. 없는 단지 코드를 물으면 API가 모든 값이 null인 항목을 보내므로 빈 값으로 돌려준다.
     * 상세 정보만 비어 있으면 기본 정보만으로 만든다.
     */
    public Optional<KaptInfo> parseInfo(String basicBody, String detailBody) {
        JsonNode basic = readBody(basicBody).path("item");
        String kaptCode = text(basic, "kaptCode");
        if (kaptCode == null) {
            return Optional.empty();
        }
        JsonNode detail = readBody(detailBody).path("item");
        Integer households = integer(basic, "kaptdaCnt");
        if (households == null || households == 0) {
            households = integer(basic, "hoCnt");
        }
        return Optional.of(new KaptInfo(
                kaptCode,
                text(basic, "kaptName"),
                text(basic, "bjdCode"),
                text(basic, "kaptAddr"),
                text(basic, "doroJuso"),
                households,
                integer(basic, "kaptDongCnt"),
                integer(basic, "kaptTopFloor"),
                date(text(basic, "kaptUsedate")),
                text(basic, "codeHeatNm"),
                text(basic, "codeHallNm"),
                integer(detail, "kaptdPcnt"),
                integer(detail, "kaptdPcntu")));
    }

    /** 결과 코드만 확인한다. 오류면 ExternalApiException을 던진다. */
    public void checkResult(String body) {
        readBody(body);
    }

    private JsonNode readBody(String body) {
        if (body == null || body.isBlank()) {
            throw new ExternalApiException("단지 정보 API 응답 본문이 비어 있음", true);
        }
        String trimmed = body.strip();
        if (trimmed.startsWith("<")) {
            Matcher matcher = XML_REASON.matcher(trimmed);
            String code = matcher.find() ? matcher.group(1) : "알 수 없음";
            throw new ExternalApiException("단지 정보 API 오류 (코드 " + code + ")", RETRYABLE_CODES.contains(code));
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(trimmed);
        } catch (JacksonException e) {
            throw new ExternalApiException("단지 정보 API 응답을 JSON으로 읽지 못함", true);
        }
        // 게이트웨이 오류는 HTTP 200, application/json으로도 온다(2026-12-02 확인, 코드 04 HTTP_ERROR).
        JsonNode gateway = root.path("OpenAPI_ServiceResponse").path("cmmMsgHeader");
        if (!gateway.isMissingNode()) {
            String code = text(gateway, "returnReasonCode");
            throw new ExternalApiException("단지 정보 API 오류: " + text(gateway, "errMsg") + " (코드 " + code + ")",
                    code != null && RETRYABLE_CODES.contains(code));
        }
        JsonNode response = root.path("response");
        String code = text(response.path("header"), "resultCode");
        if (code == null || !SUCCESS_CODES.contains(code)) {
            String message = text(response.path("header"), "resultMsg");
            throw new ExternalApiException("단지 정보 API 결과 코드 오류: " + code + " " + message,
                    code == null || RETRYABLE_CODES.contains(code));
        }
        return response.path("body");
    }

    /** 항목이 하나면 배열 대신 객체로 오는 공공데이터포털 응답이 있어서 둘 다 받는다. */
    private static List<JsonNode> asList(JsonNode node) {
        List<JsonNode> list = new ArrayList<>();
        if (node.isArray()) {
            node.forEach(list::add);
        } else if (node.isObject()) {
            JsonNode inner = node.path("item");
            if (inner.isArray()) {
                inner.forEach(list::add);
            } else if (inner.isObject()) {
                list.add(inner);
            }
        }
        return list;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asString().strip();
        return text.isEmpty() ? null : text;
    }

    /** 숫자가 문자열("26")이나 실수(453.0)로 오기도 한다. 읽을 수 없으면 null이다. */
    private static Integer integer(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isNumber()) {
            return value.intValue();
        }
        String text = text(node, field);
        if (text == null) {
            return null;
        }
        try {
            return (int) Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate date(String text) {
        if (text == null || text.length() != 8) {
            return null;
        }
        try {
            return LocalDate.parse(text, YYYYMMDD);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
