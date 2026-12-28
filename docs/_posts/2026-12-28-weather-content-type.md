---
layout: post
title: "'맑음'이 'ë§...'으로 깨진 이유: 외부 API 응답의 Content-Type과 charset"
date: 2026-12-28 00:00:00 +0900
categories: debugging
tags: [외부 API, RestClient, Content-Type, charset, HttpServer]
summary: "날씨 API가 charset 없이 text/plain을 보내자 한글이 ISO-8859-1로 읽혀 깨졌고, 점검 중 HTML 페이지는 날씨 칸에 소스째 나왔다. UTF-8 기본 변환기와 Content-Type 확인으로 고친 기록."
source_log: debug/2026-12-28.md
---

> 한 줄 요약: **외부 응답은 "몇 번 코드인가"와 "본문이 있는가"뿐 아니라 "무슨 형식인가"도 확인해야 한다.**

**Content-Type**: 응답 본문이 어떤 형식인지 알려 주는 헤더. 예) `text/plain; charset=UTF-8`, `text/html`, `application/json`.
**charset**: 바이트를 글자로 바꿀 때 쓰는 규칙(인코딩). 한글은 보통 UTF-8.

---

## 1. 문제

날씨 기능은 12-14(타임아웃), 12-20(빈 응답)에 이어 세 번째다. 이번엔 가짜 서버(JDK `HttpServer`)로 **본문은 그대로 두고 Content-Type만** 바꿔 보냈다.

| Content-Type | 본문 | 수정 전 (2회 동일) |
|---|---|---|
| `text/plain` (charset 없음) | `맑음 22℃` | **`ë§\u0091ì\u009d\u008c 22â\u0084\u0083`** |
| `text/html` (점검 페이지) | `<!DOCTYPE html>…서비스 점검 중입니다…` | **HTML 소스가 날씨 칸에 그대로** |
| `text/plain; charset=UTF-8` | `맑음 22℃` | 정상 |

우리 가짜 날씨 API는 스프링이 charset을 붙여 보내서 지금까지 문제가 안 보였다.

## 2. 원인

```java
String body = restClient.get().retrieve().body(String.class);
```

- 문자열로 바꿔 주는 `StringHttpMessageConverter`는 **charset이 없으면 ISO-8859-1**을 쓴다. `맑`의 UTF-8 3바이트(`EB A7 91`)가 라틴 문자 `ë`, `§`와 제어 문자 하나로 읽혔다.
- 본문만 꺼내고 Content-Type은 보지 않아서, HTML 문서도 "성공 응답"이 됐다.

비유하면 해외 소포를 받을 때 송장(헤더)은 안 보고 내용물만 꺼낸 셈이다. 언어가 안 적힌 설명서는 엉뚱한 사전으로 읽었고, 다른 물건이 와도 그냥 진열했다.

## 3. 해결

```java
this.restClient = RestClient.builder()
        .baseUrl(weatherUrl)
        .requestFactory(requestFactory)
        .messageConverters(converters -> converters.add(0, new StringHttpMessageConverter(StandardCharsets.UTF_8)))
        .build();
```

```java
ResponseEntity<String> response = restClient.get()
        .accept(MediaType.TEXT_PLAIN)            // "text/plain으로 주세요"
        .retrieve()
        .toEntity(String.class);                 // 본문 + 헤더를 함께 받는다
MediaType contentType = response.getHeaders().getContentType();
if (contentType != null && !MediaType.TEXT_PLAIN.isCompatibleWith(contentType)) {
    return FALLBACK;                             // HTML 등 다른 형식은 안내 문구로
}
```

- charset이 **적혀 있으면 그 값을 따르고**, 없을 때만 UTF-8을 쓴다.
- Content-Type 헤더가 **아예 없으면** 지금처럼 받아들인다. 너무 엄격하면 정상 응답까지 버릴 수 있어서다.

> 💡 **Best Practice**: 외부 API 클라이언트는 `Accept`를 명시하고, 응답의 Content-Type을 확인한 다음 본문을 해석한다. JSON API라면 DTO로 바로 받고, 형식이 다르면 예외를 잡아 대체 응답으로 바꾸는 흐름을 한 클래스(어댑터)에 모아 둔다.

## 4. 테스트

| Content-Type | 수정 후 (2회 동일) |
|---|---|
| `text/plain` (charset 없음) | `맑음 22℃` |
| `text/html` | `날씨 정보를 불러오지 못했습니다` |
| `text/plain; charset=UTF-8` | `맑음 22℃` |

전체 **86건 통과, 실패 0건** (2회 동일). 타임아웃(`Mission9`, 1020ms)과 빈 응답 테스트도 그대로 통과했다. 실제 외부 날씨 API로는 **미확인**이다.

## 5. 배운 점

1. 외부 응답 점검 목록에 **Content-Type과 charset**을 넣는다. (상태 코드 → 본문 유무 → 형식 → 내용)
2. 스프링 문자열 변환기의 **기본 charset은 ISO-8859-1**이다. 한글 서비스라면 UTF-8을 명시한다.
3. 가짜 서버로 **헤더만 바꿔 보내는 테스트**는 실제 서버 없이도 이런 경계를 재현해 준다.

## 다음에 해 볼 것

- `charset=EUC-KR`로 명시된 응답도 제대로 읽는지 테스트 추가하기
