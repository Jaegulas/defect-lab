---
layout: post
title: "AI를 기다리는 5초 동안 DB 커넥션은 누가 쥐고 있을까: 외부 호출과 트랜잭션 경계"
date: 2026-12-22 00:00:00 +0900
categories: debugging
tags: [Transactional, 트랜잭션 경계, HikariCP, 외부 API, AI]
summary: "클래스에 붙인 @Transactional(readOnly = true) 하나 때문에 AI 응답을 기다리는 동안 DB 커넥션이 묶여 있었다. 테스트로 '트랜잭션 true, 커넥션 1'을 잡고, 트랜잭션을 걷어내 'false, 0'으로 만든 기록."
source_log: debug/2026-12-22.md
---

> 한 줄 요약: **`@Transactional` 메서드 안에서 느린 외부 API를 부르면, 기다리는 시간 내내 DB 커넥션이 묶인다.** `readOnly`여도 마찬가지다.

**트랜잭션 경계**: 트랜잭션이 시작되고 끝나는 지점. 이 사이에서는 DB 커넥션 하나를 계속 쓴다.
**커넥션 풀(HikariCP)**: DB 연결을 미리 몇 개 만들어 두고 빌려주는 보관함. 스프링 부트 기본은 10개다.

---

## 1. 문제

AI 코스 추천은 두 단계다. ① AI에게 관광지 번호를 묻고 ② DB에서 그 관광지들을 조회한다. 실제 팀 프로젝트에서 ①은 OpenRouter 모델 호출이라 수 초가 걸릴 수 있다.

가짜 AI가 호출되는 **바로 그 순간**의 상태를 기록하는 테스트를 만들었다.

```java
given(aiPlanner.recommendPlaceIds(anyString())).willAnswer(inv -> {
    txActive[0] = TransactionSynchronizationManager.isActualTransactionActive(); // 지금 트랜잭션 안인가?
    activeConnections[0] = dataSource.unwrap(HikariDataSource.class)
            .getHikariPoolMXBean().getActiveConnections();                         // 빌려 간 커넥션 수
    return List.of(haeundae, gwangalli);
});
```

| AI 호출 순간 | 기대 | 수정 전 (2회 동일) |
|---|---|---|
| 트랜잭션 | 없음 | **있음 (true)** |
| 사용 중 커넥션 | 0개 | **1개** |

## 2. 원인

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)   // ← 클래스 전체에 적용
public class AiCourseService {
    public List<PlaceView> recommend(String request) {
        List<Long> aiIds = aiPlanner.recommendPlaceIds(request); // 이미 트랜잭션 안, 커넥션 보유 중
        ...
        placeRepository.findAllById(ids);                        // 실제 DB 사용은 여기뿐
```

- 프록시가 `recommend()` 호출을 가로채 **메서드 시작 시점에 커넥션을 빌리고 트랜잭션을 연다.** 메서드가 끝나야 돌려준다.
- AI 호출은 DB와 상관없지만 **트랜잭션 안쪽에 있으니 그 시간도 커넥션 점유 시간에 포함**된다.
- 비유하면 은행 창구 번호표를 받은 채로 밖에 나가 전화 통화를 5분 하는 상황이다. 그동안 창구 하나가 그냥 비어 있다.

AI가 5초 걸리고 추천 요청이 동시에 10건 오면, 풀의 10개가 모두 AI를 기다리는 데 묶여 **로그인·맛집 목록 같은 다른 화면까지 커넥션을 못 받을 수 있다**(추정, 부하 테스트는 미측정).

## 3. 해결

```java
@Service
@RequiredArgsConstructor
// 클래스 단위 @Transactional 제거: AI 호출은 트랜잭션 밖에서 한다
public class AiCourseService {
    public List<PlaceView> recommend(String request) {
        List<Long> aiIds = aiPlanner.recommendPlaceIds(request); // 커넥션 없이 대기
        ...
        for (Place place : placeRepository.findAllById(ids)) {   // 리포지토리 자체 트랜잭션으로 짧게
            placesById.put(place.getId(), new PlaceView(place.getId(), place.getName(), place.getArea()));
        }
```

- `SimpleJpaRepository`(스프링 데이터 JPA 기본 구현)는 조회 메서드에 이미 `@Transactional(readOnly = true)`가 있다. 그래서 **조회하는 순간에만** 커넥션을 쓴다.
- 조회 결과는 바로 DTO(`PlaceView`)로 바꾼다. `Place`엔 지연 로딩 연관이 없어 트랜잭션 밖에서도 `LazyInitializationException`이 나지 않는다.

> 💡 **Best Practice**: 외부 호출(AI, 결제, 메일, 날씨)은 **트랜잭션 밖**에 두고, 트랜잭션은 "DB 읽기·쓰기만" 짧게 감싼다. 외부 결과를 저장까지 해야 한다면 `외부 호출 → @Transactional 저장 메서드 호출` 순서로 **다른 빈의 메서드**로 나눈다(같은 클래스 안에서 부르면 프록시를 거치지 않아 @Transactional이 적용되지 않는다).

> ⚠️ 신입이 자주 하는 실수: "서비스 클래스엔 일단 `@Transactional`을 붙인다"는 습관. 대부분은 무해하지만, **느린 작업이 섞인 메서드**에선 오늘 같은 커넥션 점유가 생긴다.

## 4. 테스트

| AI 호출 순간 | 수정 후 (2회 동일) |
|---|---|
| 트랜잭션 | false |
| 사용 중 커넥션 | 0개 |
| 없는 번호(9999) 제외·AI 순서 유지 | 통과 |

전체 **64건 통과, 실패 0건** (2회 동일). 12-02 일괄 조회, 12-15 AI null 응답 테스트도 그대로 통과했다. 실제 응답 시간과 동시 요청 시 풀 고갈은 **미측정**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*AiCallTransactionBoundaryTest" --tests "*AiCourse*"
```

## 5. 배운 점

1. **트랜잭션 = 커넥션 대여 기간**이다. 그 안에 무엇을 넣을지 고민한다.
2. **`readOnly`는 쓰기를 막을 뿐 커넥션을 아끼지 않는다.**
3. "트랜잭션 안인가?"는 `TransactionSynchronizationManager`로, "커넥션을 몇 개 쓰나?"는 Hikari MXBean으로 **테스트에서 직접 확인**할 수 있다.

## 다음에 해 볼 것

- AI 호출을 `Thread.sleep(2000)`으로 늦추고 `maximumPoolSize=2`에서 동시 요청 5건을 보내 수정 전후 실패 수 비교
- 외부 전송 후 DB 저장이 실패하면 어떻게 되는지(전송은 이미 나감) 확인하고 `@TransactionalEventListener(AFTER_COMMIT)`와 비교
