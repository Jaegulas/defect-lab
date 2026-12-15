---
layout: post
title: "동시에 누른 북마크 10개, 5초 멈춘 화면: 경쟁 상태와 외부 API 타임아웃 잡기"
date: 2026-12-14 12:00:00 +0900
categories: debugging
tags: [Spring Boot, JPA, 동시성, 유니크 제약, RestClient, 타임아웃]
source_log: debug/2026-12-14.md
summary: "확인하고 저장하는 코드는 동시에 오면 깨지고, 타임아웃 없는 외부 API는 우리 화면까지 멈춘다. 유니크 제약과 타임아웃·대체 응답으로 고친 기록."
---



> 한 줄 요약: **"확인하고 저장"은 동시에 오면 깨지고, 외부 API는 "기다리는 시간"을 정해 주지 않으면 우리 서비스까지 같이 멈춘다.** DB 유니크 제약과 타임아웃·대체 응답으로 두 결함을 고쳤다.

새 노트북에 MySQL 8.4를 깔고 전체 테스트를 돌렸더니 35건 중 2건이 빨간불이었다. 하나는 북마크 동시 중복, 하나는 날씨 API 무한 대기. 이 글은 두 결함을 **테스트로 재현 → 원인 확인 → 수정 → 재검증**한 기록이다.

---

## 1. 문제

| 사례 | 기대 | 수정 전 (2회 실행) |
|---|---|---|
| 같은 회원·같은 관광지로 30개 스레드가 동시에 `bookmark()` | bookmark 행 1개 | **10개, 10개** |
| 5초 뒤 응답하는 가짜 날씨 서버 | 2초 안에 안내 문구 | **5192ms, 5144ms** 기다린 뒤 "맑음 22℃" |
| 아무도 듣지 않는 포트(꺼진 날씨 서버) | 안내 문구 | `ResourceAccessException` → 화면 500 |

## 2. 원인

### 2-1. 북마크: 확인과 저장 사이의 틈 (경쟁 상태)

**경쟁 상태(race condition)**: 여러 스레드가 같은 데이터를 거의 동시에 다룰 때, 실행 순서에 따라 결과가 달라지는 버그.

```java
if (bookmarkRepository.existsByMemberIdAndPlaceId(memberId, placeId)) { // ① 있나?
    throw new IllegalStateException("이미 북마크한 관광지입니다");
}
bookmarkRepository.save(new Bookmark(member, place));                  // ② 저장
```

비유하자면 **화장실 문을 "노크해 보고" 들어가는 방식**이다. 두 사람이 동시에 노크하면 둘 다 대답이 없으니 둘 다 문을 연다. ①과 ② 사이가 아무리 짧아도, 동시에 온 요청들은 모두 "아직 없음"을 보고 각자 INSERT 했다. 테이블에는 (회원, 관광지) 조합을 막는 **유니크 제약**이 없어서 DB도 막아 주지 못했다.

> 30건이 아니라 10건만 들어간 이유는 HikariCP 기본 커넥션 풀 크기(10)만큼만 동시에 실행됐기 때문으로 **추정**한다. 풀 크기를 바꿔 확인하지는 않았다.

### 2-2. 날씨: 타임아웃 없는 RestClient

`RestClient`를 만들 때 타임아웃을 지정하지 않았다. 기본값은 사실상 **무한 대기**라서, 외부 서버가 5초 걸리면 관광지 목록 화면도 5초 넘게 멈췄다. 예외 처리도 없어서 외부 서버가 꺼지면 `ResourceAccessException`이 그대로 올라가 500 오류가 났다. 날씨는 화면 위쪽의 **부가 정보**인데, 부가 정보 때문에 핵심 기능(목록)이 죽은 셈이다.

## 3. 해결

### 3-1. 북마크: DB가 최종 문지기가 되게

```java
@Table(name = "bookmark",
       uniqueConstraints = @UniqueConstraint(
           name = "uk_bookmark_member_place",
           columnNames = {"member_id", "place_id"}))
```

- `existsBy...` 확인은 **그대로 둔다**. 평소의 중복 클릭은 여기서 빠르고 친절하게 걸러진다.
- 동시에 몰린 경우만 **유니크 제약**이 막는다. 두 번째 INSERT는 `DataIntegrityViolationException`이 되고, 기존 `TripController`가 이 예외를 잡아 "이미 북마크한 관광지입니다"로 안내한다.
- 운영 DB였다면 **기존 중복 행을 먼저 정리한 뒤** 제약을 추가해야 한다. (테스트 DB는 `ddl-auto: create`라 테이블을 새로 만들 때 생겼다.)

> 다른 선택지와 비교: 비관적 락(`SELECT ... FOR UPDATE`)은 "아직 없는 행"을 잠글 수 없어 이 경우엔 맞지 않고, 분산 락(Redis)은 서버 한 대짜리 연습 프로젝트에 과하다. "같은 조합은 하나뿐"이라는 규칙은 데이터 규칙이므로 **DB 제약이 가장 단순하고 확실한 답**이다.

### 3-2. 날씨: 타임아웃 + 대체 응답(fallback)

```java
SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
requestFactory.setConnectTimeout(Duration.ofMillis(500)); // TCP 연결까지 최대 0.5초
requestFactory.setReadTimeout(Duration.ofSeconds(1));     // 응답 본문까지 최대 1초

try {
    return restClient.get().retrieve().body(String.class);
} catch (RestClientException e) {   // 시간 초과·연결 거부·4xx/5xx 모두 이 계열
    log.warn("날씨 API 호출 실패: {}", e.getMessage());
    return "날씨 정보를 불러오지 못했습니다";
}
```

- **재시도는 넣지 않았다.** 이미 느린 서버에 다시 요청하면 기다리는 시간만 늘어난다.
- 부가 정보는 실패해도 화면은 보여 주는 쪽(**우아한 성능 저하, graceful degradation**)을 택했다.

## 4. 테스트

| 사례 | 수정 후 (2회 동일) |
|---|---|
| 북마크 30스레드 동시 | 1개 |
| 다른 회원 두 명이 같은 관광지 북마크 (과잉 차단 확인) | 2개, 통과 |
| 느린 날씨 API | 1082ms, 1056ms, 안내 문구 |
| 빠른 날씨 API | "흐림 18℃" 그대로 |
| 꺼진 날씨 API | 안내 문구 |

전체 **38건 통과, 실패 0건** (2회 동일). 실행 환경: Windows 11, JDK 21, MySQL 8.4.9, Spring Boot 3.4.

```powershell
$env:JAVA_HOME="C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot"
.\gradlew.bat cleanTest test --tests "*Mission7*" --tests "*Mission9*"
```

> 측정하지 않은 것: 실제 브라우저에서 관광지 목록 화면의 응답 시간과 SQL 실행 수는 **미측정**이다.

## 5. 배운 점

1. **"있나 확인 → 저장"은 단일 스레드에서만 안전하다.** 데이터의 유일성은 애플리케이션 if문이 아니라 DB 제약으로 보장한다.
2. **외부 호출에는 항상 타임아웃을 정한다.** 기본값이 무한 대기인 클라이언트가 많다.
3. **추가한 "정상 사례" 테스트(다른 회원, 빠른 API)가 과잉 수정을 막아 준다.** 고치는 테스트만큼 "고장 내지 않았는지" 확인하는 테스트가 중요하다.

## 다음에 해 볼 것

- HikariCP `maximum-pool-size`를 바꿔서 중복 행 수가 바뀌는지 확인해 "추정"을 "측정"으로 바꾸기
- 날씨 결과를 짧게 캐시(예: Caffeine 1분)해서 외부 호출 자체를 줄이기
