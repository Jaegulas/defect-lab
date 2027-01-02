package com.academy.defectlab.trip;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 관광지 목록을 열 때마다 WeatherService.today()가 불린다. "오늘 날씨"는 몇 분 사이에 바뀌지 않으므로,
 * 짧은 시간 안의 반복 조회는 외부 API를 다시 부르지 않고 직전 결과를 써야 한다.
 * 단, 실패(안내 문구)는 기억하지 않는다. 외부 API가 살아나면 바로 진짜 날씨가 나와야 한다.
 * 스프링 없이 WeatherService만 직접 만들어 호출 수를 세는 가짜 서버(JDK HttpServer)에 붙인다.
 */
class WeatherCallCountTest {

    HttpServer server;
    String url;
    final AtomicInteger calls = new AtomicInteger();
    final AtomicBoolean down = new AtomicBoolean(false);   // true면 500으로 답한다

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/weather", ex -> {
            calls.incrementAndGet();
            if (down.get()) { ex.sendResponseHeaders(500, -1); ex.close(); return; }
            reply(ex, "맑음 22℃");
        });
        server.start();
        url = "http://localhost:" + server.getAddress().getPort() + "/weather";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    static void reply(HttpExchange ex, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/plain; charset=UTF-8");
        ex.sendResponseHeaders(200, body.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(body); }
    }

    @Test // given 같은 WeatherService(스프링 빈 1개와 같음) / when 목록 화면 10번 / then 외부 API는 1번
    void 짧은_시간에_10번_조회해도_외부_API는_한_번만_부른다() {
        WeatherService weather = new WeatherService(url);

        for (int i = 0; i < 10; i++) {
            assertThat(weather.today()).isEqualTo("맑음 22℃");
        }
        System.out.println("[측정] today() 10번 → 외부 API 호출 " + calls.get() + "번");

        assertThat(calls.get()).isEqualTo(1);
    }

    @Test // 안전 경계: 실패 결과(안내 문구)는 기억하지 않는다 → 살아나면 다음 조회에 진짜 날씨
    void 실패는_기억하지_않아_API가_살아나면_바로_날씨가_나온다() {
        WeatherService weather = new WeatherService(url);

        down.set(true);
        String first = weather.today();
        down.set(false);
        String second = weather.today();
        System.out.println("[측정] 장애 중 → '" + first + "', 복구 후 → '" + second + "', 호출 " + calls.get() + "번");

        assertThat(first).isEqualTo(WeatherService.FALLBACK);
        assertThat(second).isEqualTo("맑음 22℃");
    }

    @Test // 경계: 10분이 지나면 다시 부른다 (9분 59초엔 그대로)
    void 기억한_지_10분이_지나면_다시_부른다() {
        MutableClock clock = new MutableClock();
        WeatherService weather = new WeatherService(url, clock, WeatherService.CACHE_TTL);

        weather.today();                                   // 1번째 호출
        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        weather.today();                                   // 아직 기억 → 호출 없음
        int before = calls.get();
        clock.advance(Duration.ofSeconds(1));              // 딱 10분
        weather.today();                                   // 다시 호출
        System.out.println("[측정] 9분 59초까지 호출 " + before + "번, 10분 뒤 호출 " + calls.get() + "번");

        assertThat(before).isEqualTo(1);
        assertThat(calls.get()).isEqualTo(2);
    }

    /** 테스트에서 시간을 앞당길 수 있는 시계 */
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2027-01-02T01:00:00Z");
        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("Asia/Seoul"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }
}
