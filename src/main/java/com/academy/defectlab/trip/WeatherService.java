package com.academy.defectlab.trip;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Slf4j
@Service
public class WeatherService {
// 외부 날씨 API를 호출해 오늘 날씨 문장을 가져온다

    static final String FALLBACK = "날씨 정보를 불러오지 못했습니다";
    // 외부 API가 느리거나 꺼져 있을 때 화면에 대신 보여 줄 문장

    private static final Duration CONNECT_TIMEOUT = Duration.ofMillis(500);
    // 연결(TCP 접속)까지 기다리는 최대 시간
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(1);
    // 접속 후 응답 본문을 기다리는 최대 시간. 날씨는 화면 위쪽 부가 정보라 1초 넘게 붙잡지 않는다

    private final RestClient restClient;

    public WeatherService(@Value("${app.weather.url}") String weatherUrl) {
        // application.yml의 app.weather.url 값을 StandardEnvironment 객체가 찾아 넣는다
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        // 타임아웃을 정하지 않으면 기본값이 '무한 대기'라서, 외부 서버가 느린 만큼 우리 화면도 같이 느려진다
        this.restClient = RestClient.builder()
                .baseUrl(weatherUrl)
                .requestFactory(requestFactory)
                .build();
        // RestClient: 다른 서버에 HTTP 요청을 보내는 객체
    }

    public String today() {
        // TripController.places()에서 호출 → 화면 위쪽에 날씨 문장으로 표시
        try {
            String body = restClient.get()
                    .retrieve()
                    .body(String.class);
            // 성공 코드(200·204)여도 본문이 비어 있을 수 있다 → body()가 null 또는 공백을 돌려준다
            if (body == null || body.isBlank()) {
                log.warn("날씨 API 응답 본문이 비어 있음");
                return FALLBACK;
            }
            return body.strip();
            // 앞뒤 공백·줄바꿈은 화면에 의미가 없어 지운다
        } catch (RestClientException e) {
            // 시간 초과(ResourceAccessException), 연결 거부, 4xx/5xx 응답 모두 RestClientException 계열이다
            // 날씨 하나 때문에 관광지 목록 화면 전체가 500으로 깨지지 않게 안내 문구로 바꾼다
            log.warn("날씨 API 호출 실패: {}", e.getMessage());
            return FALLBACK;
        }
    }
}
