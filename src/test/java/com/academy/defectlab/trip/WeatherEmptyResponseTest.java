package com.academy.defectlab.trip;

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
 * 외부 날씨 API가 '성공(200·204)'이라고 답했지만 본문이 비어 있으면, 빈 칸 대신 안내 문구를 보여 줘야 한다.
 * 스프링 없이 WeatherService만 직접 만들어 가짜 서버(JDK HttpServer)에 붙인다.
 */
class WeatherEmptyResponseTest {

    static HttpServer server;
    static String base;

    @BeforeAll
    static void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/empty", ex -> { ex.sendResponseHeaders(200, -1); ex.close(); });      // 200, 본문 없음
        server.createContext("/no-content", ex -> { ex.sendResponseHeaders(204, -1); ex.close(); }); // 204 No Content
        server.createContext("/blank", ex -> reply(ex, "   \n"));                                   // 공백뿐인 본문
        server.createContext("/ok", ex -> reply(ex, "  맑음 22℃\n"));                                // 정상 + 앞뒤 공백
        server.start();
        base = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    static void reply(com.sun.net.httpserver.HttpExchange ex, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/plain; charset=UTF-8");
        ex.sendResponseHeaders(200, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    String todayFrom(String path) {
        String result = new WeatherService(base + path).today();
        System.out.println("[측정] " + path + " → 결과 = " + (result == null ? "null" : "'" + result + "'"));
        return result;
    }

    @Test // given 200 + 빈 본문 / when 날씨 조회 / then 안내 문구
    void 본문이_빈_200_응답이면_안내_문구다() {
        assertThat(todayFrom("/empty")).isEqualTo(WeatherService.FALLBACK);
    }

    @Test // given 204 No Content / then 안내 문구
    void 내용_없음_204_응답이면_안내_문구다() {
        assertThat(todayFrom("/no-content")).isEqualTo(WeatherService.FALLBACK);
    }

    @Test // given 공백뿐인 본문 / then 안내 문구
    void 공백뿐인_본문이면_안내_문구다() {
        assertThat(todayFrom("/blank")).isEqualTo(WeatherService.FALLBACK);
    }

    @Test // 정상: 날씨 문장은 앞뒤 공백만 지우고 그대로 보여 준다
    void 정상_응답은_앞뒤_공백만_지운다() {
        assertThat(todayFrom("/ok")).isEqualTo("맑음 22℃");
    }
}
