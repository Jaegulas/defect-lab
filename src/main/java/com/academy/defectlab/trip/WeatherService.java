package com.academy.defectlab.trip;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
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
                .messageConverters(converters -> converters.add(0, new StringHttpMessageConverter(StandardCharsets.UTF_8)))
                // 기존: 기본 StringHttpMessageConverter는 Content-Type에 charset이 없으면 ISO-8859-1로 읽었다
                //       → "text/plain"으로 온 UTF-8 한글 "맑음 22℃"가 "ë§\u0091ì\u009d\u008c 22â\u0084\u0083"로 깨졌다
                // UTF-8을 기본으로 쓰는 변환기를 맨 앞에 둔다 (charset이 적혀 있으면 그 값을 그대로 따른다)
                .build();
        // RestClient: 다른 서버에 HTTP 요청을 보내는 객체
    }

    public String today() {
        // TripController.places()에서 호출 → 화면 위쪽에 날씨 문장으로 표시
        try {
            ResponseEntity<String> response = restClient.get()
                    .accept(MediaType.TEXT_PLAIN)
                    .retrieve()
                    .toEntity(String.class);
            MediaType contentType = response.getHeaders().getContentType();
            if (contentType != null && !MediaType.TEXT_PLAIN.isCompatibleWith(contentType)) {
                // 기존: 형식을 보지 않고 본문을 그대로 썼다 → 점검 중 HTML 페이지(200, text/html)의 소스가 날씨 칸에 나왔다
                log.warn("날씨 API 응답 형식이 text/plain이 아님: {}", contentType);
                return FALLBACK;
            }
            String body = response.getBody();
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
