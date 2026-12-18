---
layout: post
title: "없는 맛집을 열었더니 서버 고장? 500 대신 404로 답하게 고치기"
date: 2026-12-18 00:00:00 +0900
categories: debugging
tags: [Spring MVC, 예외 처리, HTTP 상태 코드, MockMvc, ResponseStatus]
summary: "없는 맛집 번호로 상세·찜을 요청하면 IllegalArgumentException이 처리되지 않아 서버 오류가 됐다. '없음'을 뜻하는 예외를 따로 만들어 404로 답하게 한 기록."
source_log: debug/2026-12-18.md
---

> 한 줄 요약: **"없는 자원"은 서버 고장이 아니다.** 예외 종류가 곧 HTTP 상태의 의미가 되도록, "맛집 없음"을 전용 예외로 나눴다.

주소창의 `/stores/3`을 `/stores/999999`로 바꾸면 무엇이 보여야 할까? 정답은 "그런 맛집은 없어요(404)"다. 그런데 이 프로젝트에서는 처리되지 않은 예외가 그대로 올라갔다.

**HTTP 상태 코드**: 서버가 응답과 함께 보내는 세 자리 숫자. 4xx는 "요청 쪽 문제", 5xx는 "서버 쪽 문제"를 뜻한다.

---

## 1. 문제

MockMvc로 세 가지를 요청했다.

| 사례 | 요청 | 수정 전 (2회 동일) |
|---|---|---|
| 없는 맛집 상세 | `GET /stores/999999` | 처리되지 않은 `IllegalArgumentException` |
| 없는 맛집 찜 | `POST /stores/999999/zzim` | 같은 예외, 찜 행 0 |
| 있는 맛집 상세 | `GET /stores/{있는 번호}` | 200 (정상) |

MockMvc는 처리되지 않은 예외를 테스트 밖으로 던진다. 실제 서버라면 Spring Boot 기본 오류 처리로 **500**이 됐을 것이다(**추정**, 브라우저로는 확인하지 않음).

## 2. 원인

```java
public Store findStore(Long storeId) {
    return storeRepository.findById(storeId)
            .orElseThrow(() -> new IllegalArgumentException("맛집이 없습니다"));
}
```

- "맛집 없음"을 `IllegalArgumentException`으로 알렸지만, 이걸 404로 바꿔 주는 처리기가 어디에도 없었다.
- 찜 컨트롤러는 "이미 찜함" 예외만 `catch`해서, "맛집 없음"은 그대로 빠져나갔다.
- 다행히 데이터는 안전했다. 찜 수 증가 UPDATE가 0행을 바꾸자마자 예외가 나서 찜 행은 생기지 않았다. **응답만 틀렸다.**

비유하면, 없는 책을 찾는 손님에게 "그 책은 없어요" 대신 "도서관 전산 고장"이라고 안내한 셈이다. 손님도, 운영자(500 알림을 받는 사람)도 헷갈린다.

## 3. 해결

```java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class StoreNotFoundException extends RuntimeException {
    public StoreNotFoundException(Long storeId) {
        super("맛집이 없습니다: " + storeId);
    }
}
```

`findStore()`와 `zzim()`의 "맛집 없음"만 이 예외로 바꿨다. 스프링의 `ResponseStatusExceptionResolver`가 `@ResponseStatus`를 읽어 404로 응답한다.

- **왜 전역 `@ControllerAdvice`가 아닌가**: `IllegalArgumentException`을 통째로 404로 바꾸면 고객·리뷰 등 다른 기능의 응답까지 바뀐다. 오늘은 영향 범위를 맛집으로 한정했다.

> 💡 **Best Practice**: REST API라면 `@RestControllerAdvice`에서 도메인 예외를 모아 처리하고, 응답 본문은 RFC 9457 `ProblemDetail`(Spring 6+) 형식으로 통일하는 경우가 많다. 화면(Thymeleaf) 앱이라면 `templates/error/404.html`을 두어 친절한 안내 페이지를 보여 줄 수 있다.

## 4. 테스트

| 사례 | 수정 후 (2회 동일) |
|---|---|
| 없는 맛집 상세 | 404 |
| 없는 맛집 찜 | 404, 찜 행 0 |
| 있는 맛집 상세 | 200 |

전체 **52건 통과, 실패 0건** (2회 동일). 실행 환경은 리눅스 컨테이너, OpenJDK 21, MySQL 8.0.46이다. 응답 시간은 **미측정**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*StoreNotFoundTest" --tests "*Mission2*"
```

## 5. 배운 점

1. **"없음"은 4xx, "고장"은 5xx.** 상태 코드가 틀리면 모니터링 알림과 사용자 안내가 모두 틀어진다.
2. **범용 예외(`IllegalArgumentException`)는 의미가 넓다.** HTTP로 나가는 예외는 의미가 분명한 도메인 예외로 나눈다.
3. **정상 경계 테스트(있는 맛집 200)를 같이 둔다.** 고친 뒤 정상 요청까지 막지 않았는지 확인할 수 있다.

## 다음에 해 볼 것

- `templates/error/404.html`로 안내 페이지 만들기
- 고객·리뷰의 "없음" 예외도 같은 방식으로 정리하고 `@ControllerAdvice`로 모을지 검토
