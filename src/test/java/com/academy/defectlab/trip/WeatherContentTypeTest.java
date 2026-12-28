package com.academy.defectlab.trip;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 외부 날씨 API의 응답 '형식'(Content-Type)이 기대와 다를 때.
 * 1) charset 없이 text/plain 으로 UTF-8 한글을 보내면 글자가 깨지지 않아야 한다.
 * 2) 점검 중 HTML 페이지를 200으로 보내면 HTML 소스를 날씨 칸에 그대로 보여 주면 안 된다.
 */
class WeatherContentTypeTest {

    static HttpServer server;
    static String base;

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/no-charset", ex -> reply(ex, "text/plain", "맑음 22℃"));                 // charset 표기 없음
        server.createContext("/utf8", ex -> reply(ex, "text/plain; charset=UTF-8", "맑음 22℃"));       // 정상
        server.createContext("/html", ex -> reply(ex, "text/html; charset=UTF-8",
                "<!DOCTYPE html><html><body><h1>서비스 점검 중입니다</h1></body></html>"));              // 점검 페이지
        server.start();
        base = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    static void reply(HttpExchange ex, String contentType, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);   // 본문은 항상 UTF-8 바이트
        ex.getResponseHeaders().add("Content-Type", contentType);
        ex.sendResponseHeaders(200, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    String todayFrom(String path) {
        String result = new WeatherService(base + path).today();
        System.out.println("[측정] " + path + " → 결과 = '" + result + "'");
        return result;
    }

    @Test // given text/plain(charset 없음) + UTF-8 한글 / then 한글 그대로
    void charset이_없어도_한글이_깨지지_않는다() {
        assertThat(todayFrom("/no-charset")).isEqualTo("맑음 22℃");
    }

    @Test // given 200 + text/html 점검 페이지 / then HTML 소스 대신 안내 문구
    void HTML_페이지가_오면_안내_문구를_보여준다() {
        assertThat(todayFrom("/html")).isEqualTo(WeatherService.FALLBACK);
    }

    @Test // 정상: charset=UTF-8 표기된 응답
    void charset이_있는_정상_응답은_그대로다() {
        assertThat(todayFrom("/utf8")).isEqualTo("맑음 22℃");
    }
}
