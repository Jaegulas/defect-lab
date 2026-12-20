---
layout: post
title: "예외가 안 났다고 성공일까? 날씨 API의 '빈 성공 응답' 처리하기"
date: 2026-12-20 00:00:00 +0900
categories: debugging
tags: [RestClient, 외부 API, null 처리, 경계값 테스트, HttpServer]
summary: "시간 초과와 오류는 대비했지만, 날씨 API가 200·204로 빈 본문을 주면 null이 그대로 화면까지 갔다. 가짜 서버로 응답 모양별 테스트를 만들고 빈 값을 안내 문구로 바꾼 기록."
source_log: debug/2026-12-20.md
---

> 한 줄 요약: **예외가 없다고 값이 있는 건 아니다.** 외부 호출은 "실패"뿐 아니라 "성공했지만 내용 없음"도 대비해야 한다.

12-14에 날씨 API의 시간 초과와 오류 응답을 안내 문구로 바꿨다. 그때 테스트는 "느린 서버"와 "빠른 서버" 두 가지였다. 오늘은 그 사이의 빈틈인 **"빠르고 성공했는데 비어 있는 응답"**을 확인했다.

**204 No Content**: "요청은 성공했고, 돌려줄 본문은 없다"는 HTTP 상태 코드.

---

## 1. 문제

JDK 내장 `HttpServer`로 가짜 날씨 서버를 띄워 네 가지 응답을 줬다.

| 가짜 서버 응답 | 수정 전 결과 (2회 동일) |
|---|---|
| 200, 본문 없음 | `null` |
| 204 No Content | `null` |
| 200, 공백뿐 | `"   \n"` 그대로 |
| 200, `"  맑음 22℃\n"` | 공백까지 그대로 |

화면 템플릿은 `|오늘 날씨: ${weather}|`라서, `null`이면 **"오늘 날씨: "만 덩그러니** 보였을 것이다(**추정**, 브라우저로 확인하지 않음).

## 2. 원인

```java
try {
    return restClient.get().retrieve().body(String.class);   // 본문이 없으면 null
} catch (RestClientException e) {
    return FALLBACK;   // 시간 초과·4xx·5xx만 여기로 온다
}
```

- `RestClient.body()`는 본문이 없으면 **예외 없이 `null`**을 돌려준다.
- 상태 코드는 성공이라 `RestClientException`이 나지 않는다. 12-14에 만든 `catch`는 실패만 잡는다.

비유하면, 택배 기사가 "배송 완료"라고 알려 줬는데 상자가 비어 있는 상황이다. 배송 실패만 확인하던 우리는 빈 상자를 그대로 진열대에 올렸다.

## 3. 해결

```java
String body = restClient.get().retrieve().body(String.class);
if (body == null || body.isBlank()) {
    log.warn("날씨 API 응답 본문이 비어 있음");
    return FALLBACK;
}
return body.strip();
```

- 빈 값과 공백은 실패와 같은 안내 문구로 바꾼다. 화면 코드는 그대로 둔다.
- 정상 문장도 앞뒤 공백과 줄바꿈을 지운다.
- 시간 초과 설정(연결 0.5초, 읽기 1초)은 건드리지 않았다.

> 💡 **Best Practice**: 외부 응답은 문자열보다 **DTO(record)로 받아 필드 단위로 검증**하는 편이 안전하다. 예를 들어 `WeatherResponse(String summary, Double temp)`로 받고, 필수 필드가 비면 기본값을 쓴다. 장애가 잦은 API라면 Resilience4j의 서킷 브레이커로 일정 시간 호출을 쉬게 하는 방법도 있다.

## 4. 테스트

| 가짜 서버 응답 | 수정 후 (2회 동일) |
|---|---|
| 200, 본문 없음 | "날씨 정보를 불러오지 못했습니다" |
| 204 No Content | 안내 문구 |
| 200, 공백뿐 | 안내 문구 |
| 200, `"  맑음 22℃\n"` | `"맑음 22℃"` |
| 5초 지연 (기존 `Mission9`) | 1022ms 만에 안내 문구 |

전체 **59건 통과, 실패 0건** (2회 동일). 이 테스트는 스프링을 띄우지 않고 `new WeatherService(가짜 서버 주소)`로 바로 만든다. 그래서 응답 모양을 바꿔 가며 빠르게 확인할 수 있다.

```powershell
.\gradlew.bat cleanTest test --tests "*WeatherEmptyResponseTest" --tests "*Mission9*"
```

## 5. 배운 점

1. **예외가 없다고 값이 있는 것은 아니다.** "성공 + 빈 값"을 따로 검사한다.
2. **외부 응답 테스트는 응답 모양별로 만든다.** 느림, 오류, 빈 값, 공백, 정상. 가짜 서버(`HttpServer`, WireMock)를 쓰면 쉽다.
3. **생성자 주입이면 스프링 없이도 테스트할 수 있다.** `WeatherService`가 주소를 생성자로 받아서 단위 테스트가 쉬웠다.

## 다음에 해 볼 것

- 날씨 응답을 JSON + record DTO로 바꾸고 필드 검증하기
- WireMock으로 같은 테스트를 다시 써 보고 HttpServer와 비교
