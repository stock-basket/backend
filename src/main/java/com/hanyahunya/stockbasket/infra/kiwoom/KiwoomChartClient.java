package com.hanyahunya.stockbasket.infra.kiwoom;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 키움증권 REST API — 분봉(ka10080) / 일봉(ka10081) / 주봉(ka10082) 차트 조회.
 *
 * 응답 필드명은 실제 API 응답과 맞춰야 합니다.
 * 현재 타겟:
 *   ka10080 output key: "stk_min_pole"
 *     item fields: cntr_time, cur_pric, open_pric, high_pric, low_pric, acml_trde_vol
 *   ka10081/ka10082 output key: "stk_dt_pole" / "stk_wk_pole"
 *     item fields: stck_bsop_date, stck_clpr, stck_oprc, stck_hgpr, stck_lwpr, acml_vol
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KiwoomChartClient {

    private static final String CHART_PATH = "/api/dostk/chart";
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final KiwoomProperties props;
    private final KiwoomTokenManager tokenManager;
    private final ObjectMapper objectMapper;

    public record CandleDto(String time, long open, long high, long low, long close, long volume) {}

    /** 분봉 — 당일(장중) 또는 최근 거래일 1분봉 전체 */
    public List<CandleDto> fetchMinuteCandles(String stockCode) {
        String body = """
                {"stk_cd":"%s","tic_scope":"1","upd_stkpc_tp":"0"}
                """.formatted(stockCode).strip();

        JsonNode root = call("ka10080", body);
        if (root == null) return Collections.emptyList();

        JsonNode arr = findArray(root, "stk_min_pole_chart_qry");
        if (arr == null) return Collections.emptyList();

        List<CandleDto> result = new ArrayList<>();
        for (JsonNode item : arr) {
            try {
                // cntr_tm = "20260520153000" (YYYYMMDDHHMMSS)
                String cntrTm = item.path("cntr_tm").asText();
                String minuteStr = cntrTm.substring(0, 8) + " "
                        + cntrTm.substring(8, 10) + ":" + cntrTm.substring(10, 12);
                result.add(new CandleDto(
                        minuteStr,
                        parseLong(item, "open_pric"),
                        parseLong(item, "high_pric"),
                        parseLong(item, "low_pric"),
                        parseLong(item, "cur_prc"),
                        parseLong(item, "trde_qty")
                ));
            } catch (Exception e) {
                log.debug("[KiwoomChart] 분봉 item 파싱 실패: {}", e.getMessage());
            }
        }
        return result;
    }

    /** 일봉 — 오늘 기준 최근 100 거래일 */
    public List<CandleDto> fetchDailyCandles(String stockCode) {
        String baseDate = LocalDate.now(KST).format(DATE_FMT);
        String body = """
                {"stk_cd":"%s","base_dt":"%s","upd_stkpc_tp":"0"}
                """.formatted(stockCode, baseDate).strip();

        JsonNode root = call("ka10081", body);
        if (root == null) return Collections.emptyList();

        JsonNode arr = findArray(root, "stk_dt_pole_chart_qry");
        if (arr == null) return Collections.emptyList();

        List<CandleDto> result = new ArrayList<>();
        for (JsonNode item : arr) {
            try {
                // dt = "20260520" (YYYYMMDD)
                String date = formatDate(item.path("dt").asText());
                result.add(new CandleDto(
                        date,
                        parseLong(item, "open_pric"),
                        parseLong(item, "high_pric"),
                        parseLong(item, "low_pric"),
                        parseLong(item, "cur_prc"),
                        parseLong(item, "trde_qty")
                ));
            } catch (Exception e) {
                log.debug("[KiwoomChart] 일봉 item 파싱 실패: {}", e.getMessage());
            }
        }
        return result;
    }

    /** 주봉 — 오늘 기준 최근 100 주 */
    public List<CandleDto> fetchWeeklyCandles(String stockCode) {
        String baseDate = LocalDate.now(KST).format(DATE_FMT);
        String body = """
                {"stk_cd":"%s","base_dt":"%s","upd_stkpc_tp":"0"}
                """.formatted(stockCode, baseDate).strip();

        JsonNode root = call("ka10082", body);
        if (root == null) return Collections.emptyList();

        JsonNode arr = findArray(root, "stk_stk_pole_chart_qry");
        if (arr == null) return Collections.emptyList();

        List<CandleDto> result = new ArrayList<>();
        for (JsonNode item : arr) {
            try {
                // dt = "20260518" (해당 주 마지막 거래일)
                String date = formatDate(item.path("dt").asText());
                result.add(new CandleDto(
                        date,
                        parseLong(item, "open_pric"),
                        parseLong(item, "high_pric"),
                        parseLong(item, "low_pric"),
                        parseLong(item, "cur_prc"),
                        parseLong(item, "trde_qty")
                ));
            } catch (Exception e) {
                log.debug("[KiwoomChart] 주봉 item 파싱 실패: {}", e.getMessage());
            }
        }
        return result;
    }

    private JsonNode call(String apiId, String body) {
        try {
            String token = tokenManager.getValidToken();
            String url = props.restUrl() + CHART_PATH;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + token)
                    .header("api-id", apiId)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());

            log.debug("[KiwoomChart] {} HTTP {} — body: {}", apiId, response.statusCode(),
                    response.body().length() > 500 ? response.body().substring(0, 500) + "…" : response.body());

            JsonNode root = objectMapper.readTree(response.body());
            String rspCd = root.path("rsp_cd").asText("0");
            if (!"0".equals(rspCd)) {
                log.warn("[KiwoomChart] {} 응답 오류 rsp_cd={} msg={}",
                        apiId, rspCd, root.path("rsp_msg").asText());
                return null;
            }
            return root;
        } catch (Exception e) {
            log.error("[KiwoomChart] {} 호출 실패: {}", apiId, e.getMessage());
            return null;
        }
    }

    /** 응답에서 배열 필드 탐색 — 후보 키 이름들 순서대로 시도 */
    private JsonNode findArray(JsonNode root, String... candidates) {
        for (String key : candidates) {
            JsonNode node = root.path(key);
            if (node.isArray() && !node.isEmpty()) return node;
        }
        // 후보 중 없으면 ObjectNode properties() 탐색 (Jackson 3.x)
        if (root instanceof tools.jackson.databind.node.ObjectNode objectNode) {
            for (var entry : objectNode.properties()) {
                if (entry.getValue().isArray() && !entry.getValue().isEmpty()) {
                    log.debug("[KiwoomChart] 배열 필드 자동 탐색: {}", entry.getKey());
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    /** YYYYMMDD → yyyy-MM-dd */
    private String formatDate(String raw) {
        if (raw == null || raw.length() != 8) return raw;
        return raw.substring(0, 4) + "-" + raw.substring(4, 6) + "-" + raw.substring(6, 8);
    }

    private long parseLong(JsonNode item, String... keys) {
        for (String key : keys) {
            JsonNode node = item.path(key);
            if (!node.isMissingNode() && !node.isNull()) {
                String text = node.asText("").replaceAll("[^0-9]", "");
                if (!text.isEmpty()) return Long.parseLong(text);
            }
        }
        return 0L;
    }
}
