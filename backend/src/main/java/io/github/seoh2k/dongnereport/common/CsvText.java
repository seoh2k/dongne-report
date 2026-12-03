package io.github.seoh2k.dongnereport.common;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 공공데이터 CSV 파일을 읽는 공통 기능. 학교, 지하철역 파일이 함께 쓴다.
 * 공공데이터포털 CSV는 EUC-KR(MS949)인 경우가 많고, 엑셀의 "CSV UTF-8" 저장은 맨 앞에 BOM을 붙인다.
 */
public final class CsvText {

    private CsvText() {
    }

    /** UTF-8 BOM이 있거나 UTF-8로 읽히면 UTF-8, 아니면 MS949로 읽는다. */
    public static String decode(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("MS949"));
        }
    }

    /** RFC 4180 CSV. 따옴표 안의 쉼표와 줄바꿈, 두 번 쓴 따옴표("")를 처리한다. */
    public static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    /**
     * 큰 파일을 한 줄씩 읽는다. 규칙은 {@link #parse(String)}와 같고, 파일 전체를 메모리에 올리지 않는다.
     * 상가정보 파일처럼 수백 MB인 파일에 쓴다. 맨 앞의 UTF-8 BOM은 버린다.
     */
    public static void stream(Reader reader, Consumer<List<String>> rowConsumer) throws IOException {
        BufferedReader in = reader instanceof BufferedReader buffered ? buffered : new BufferedReader(reader, 1 << 16);
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean first = true;
        int c;
        while ((c = in.read()) != -1) {
            if (first) {
                first = false;
                if (c == '﻿') {
                    continue;
                }
            }
            if (quoted) {
                if (c == '"') {
                    in.mark(1);
                    int next = in.read();
                    if (next == '"') {
                        field.append('"');
                    } else {
                        quoted = false;
                        if (next != -1) {
                            in.reset();
                        }
                    }
                } else {
                    field.append((char) c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r') {
                    in.mark(1);
                    if (in.read() != '\n') {
                        in.reset();
                    }
                }
                row.add(field.toString());
                field.setLength(0);
                rowConsumer.accept(row);
                row = new ArrayList<>();
            } else {
                field.append((char) c);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rowConsumer.accept(row);
        }
    }

    /**
     * 머리글에서 열 위치를 찾는다. 열마다 여러 이름 후보를 받는다(파일 버전마다 열 이름이 조금씩 다를 수 있어서).
     * 필수 열을 찾지 못하면 실제 머리글을 함께 알려 준다.
     *
     * @param required 열 이름 → 후보 이름들
     * @param optional 없어도 되는 열
     */
    public static Map<String, Integer> columns(List<String> header, Map<String, List<String>> required,
                                               Map<String, List<String>> optional) {
        Map<String, Integer> byName = new HashMap<>();
        for (int i = 0; i < header.size(); i++) {
            byName.putIfAbsent(header.get(i).trim(), i);
        }
        Map<String, Integer> found = new HashMap<>();
        List<String> missing = new ArrayList<>();
        required.forEach((key, candidates) -> {
            Integer index = firstPresent(byName, candidates);
            if (index == null) {
                missing.add(key);
            } else {
                found.put(key, index);
            }
        });
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("파일에 필요한 열이 없음: " + missing + ", 파일의 열: " + header);
        }
        optional.forEach((key, candidates) -> {
            Integer index = firstPresent(byName, candidates);
            if (index != null) {
                found.put(key, index);
            }
        });
        return found;
    }

    /** 한 칸의 값. 열이 없거나 줄이 짧으면 빈 문자열 */
    public static String cell(List<String> row, Map<String, Integer> columns, String key) {
        Integer i = columns.get(key);
        return i != null && i < row.size() ? row.get(i).trim() : "";
    }

    /** 빈 줄(엑셀이 끝에 붙이는 ",,,," 포함)인지 */
    public static boolean isBlankRow(List<String> row) {
        return row.stream().allMatch(String::isBlank);
    }

    private static Integer firstPresent(Map<String, Integer> byName, List<String> candidates) {
        for (String candidate : candidates) {
            Integer index = byName.get(candidate);
            if (index != null) {
                return index;
            }
        }
        return null;
    }
}
