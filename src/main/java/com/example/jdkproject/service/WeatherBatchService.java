package com.example.jdkproject.service;

import com.example.jdkproject.client.KakaoAuthClient;
import com.example.jdkproject.client.KakaoMessageClient;
import com.example.jdkproject.domain.thirdparty.OAuth2Request;
import com.example.jdkproject.domain.thirdparty.OAuth2Response;
import com.example.jdkproject.entity.OAuthVo;
import com.example.jdkproject.repository.OAuthRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherBatchService {

    private final KakaoMessageClient kakaoMessageClient;
    private final KakaoAuthClient kakaoAuthClient;
    private final ObjectMapper objectMapper;
    private final OAuthRepository oAuthRepository;

    private static final String UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";


    @Scheduled(cron = "*/10 * * * * *", zone = "Asia/Seoul")
    public void sendDailyWeather() {
        log.info("날씨 배치 시작");
        try {
            Forecast f = fetchTomorrow();
            String message = buildMessage(f);
            sendKakaoMessage(refreshKakaoToken(), message);
        } catch (Exception e) {
            log.error("날씨 배치 실패", e);
        }
    }

    private Forecast fetchTomorrow() throws Exception {
        String url = "https://weather.naver.com/today/09680108?cpName=ACCUWEATHER";
        Document doc = fetchWithRetry(url);
        String scriptText = doc.select("script")
                .stream()
                .map(Element::data)
                .filter(s -> s.contains("var blockApiResult"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("blockApiResult 스크립트 없음"));

        // 2) "var blockApiResult = " 뒤부터 세미콜론(라인 끝) 전까지 JSON만 추출
        int start = scriptText.indexOf("var blockApiResult = ") + "var blockApiResult = ".length();
        int end = scriptText.indexOf(";\n", start);
        if (end == -1) end = scriptText.indexOf(";", start); // 안전장치
        String json = scriptText.substring(start, end).trim();

        // 3) Jackson으로 파싱
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(json);

        JsonNode weeklyList = root
                .path("results").path("choiceResult")
                .path("weeklyFcast~~1").path("domesticWeeklyFcastList");

        // 4) 내일(오늘+1) 날짜 찾기
        String tomorrowYmd = java.time.LocalDate.now()
                .plusDays(1)
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd"));

        for (JsonNode day : weeklyList) {
            if (day.path("aplYmd").asText().equals(tomorrowYmd)) {
                String amWetr = day.path("amWetrTxt").asText("맑음");
                String pmWetr = day.path("pmWetrTxt").asText("맑음");
                int amRainProb = day.path("amRainProb").asInt(0);
                int pmRainProb = day.path("pmRainProb").asInt(0);
                String weather = pmRainProb >= amRainProb ? pmWetr : amWetr;
                return new Forecast((int) Math.round(day.path("minTmpr").asDouble()),
                        (int) Math.round(day.path("maxTmpr").asDouble()),
                        weather);
            }
        }

        return null;
    }

    /** 403 시 3초 후 1회 재시도 */
    private Document fetchWithRetry(String url) throws Exception {
        Connection.Response res = buildConnection(url).execute();

        if (res.statusCode() == 403) {
            log.warn("403 응답 → 3초 후 재시도");
            Thread.sleep(3000);
            res = buildConnection(url).execute();
        }

        if (res.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + res.statusCode());
        }
        return res.parse();
    }

    private Connection buildConnection(String url) {
        return Jsoup.connect(url)
                .userAgent(UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8")
                .header("Referer", "https://www.naver.com/")
                .header("Cache-Control", "no-cache")
                .timeout(8000)
                .ignoreHttpErrors(true);
    }

    /** "23°" → 23 */
    private int parseTempText(String text) {
        Matcher m = Pattern.compile("(-?\\d+)").matcher(text);
        if (!m.find()) {
            throw new IllegalStateException("기온 숫자 없음. text=[" + text + "]");
        }
        return Integer.parseInt(m.group(1));
    }

    private String buildMessage(Forecast f) {
        String date = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1)
                .format(DateTimeFormatter.ofPattern("M/d(E)", Locale.KOREAN));
        return String.format(
                "%s 쩡우니아침 보고!! 🩵💛%n%n" +
                        "날씨: %s 최저기온: %d 최고기온: %d%n" +
                        "https://weather.naver.com/today/09680108%n%n" +
                        "쩡이 조심히 출근하세요 🤍🤍 %n" +
                        "우니가 필요하면 연락해!! 🩷%n%n" +
                        "✨우리의 계획🌷%n" +
                        "정은 목표: -10kg ~ -15kg %n" +
                        "우니 목표: -5kg + 턱살 없애기%n%n" +
                        "준비물: 쩡이 뽀뽀💋😘",
                date, f.weather, f.min, f.max);
    }

    @AllArgsConstructor
    private static class Forecast {
        final int min;
        final int max;
        final String weather;
    }

    private String refreshKakaoToken() {
        OAuthVo kakaoOAuth = oAuthRepository.findIdpOAuth("kakao");
        OAuth2Request request = OAuth2Request.builder()
                .grant_type("refresh_token")
                .client_id(kakaoOAuth.getClientId())
                .client_secret(kakaoOAuth.getClientSecret())
                .refresh_token(kakaoOAuth.getRefreshToken())
                .build();
        OAuth2Response response = kakaoAuthClient.getIdToken(request);

        if (response.getRefresh_token() != null) {
            kakaoOAuth.updateRefreshToken(response.getRefresh_token());
            oAuthRepository.save(kakaoOAuth);
            log.info("카카오 refresh_token 갱신 완료");
        }

        return response.getAccess_token();
    }

    private void sendKakaoMessage(String accessToken, String text) throws Exception {
        Map<String, Object> template = new LinkedHashMap<>();
        template.put("object_type", "text");
        template.put("text", text);
        template.put("link", Map.of("web_url", "https://weather.naver.com",
                "mobile_web_url", "https://weather.naver.com"));
        kakaoMessageClient.sendMemo("Bearer " + accessToken, objectMapper.writeValueAsString(template));
    }
}