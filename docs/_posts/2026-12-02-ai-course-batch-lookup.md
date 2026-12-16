---
layout: post
title: "추천 관광지마다 DB를 따로 부르던 코드를 한 번 조회로: AI 코스 일괄 조회와 순서 지키기"
date: 2026-12-02 00:00:00 +0900
categories: debugging
tags: [Spring Data JPA, findAllById, Mockito, 단위 테스트, 조회 최적화]
summary: "AI가 준 관광지 번호마다 저장소를 따로 부르던 코드를 findAllById 한 번으로 바꾸고, DB가 돌려주는 순서와 상관없이 추천 순서와 반복 방문을 지킨 기록."
source_log: debug/2026-12-02.md
---

> 한 줄 요약: **번호 목록을 받으면 하나씩 조회하지 말고 한 번에 읽은 뒤, 원래 순서대로 다시 조립한다.** 저장소 호출이 관광지 수만큼 늘던 코드를 1회로 줄였다.

AI 여행 코스 기능은 AI가 고른 관광지 번호 목록(예: [7, 3, 7])을 받아 화면에 보여 줄 관광지 목록으로 바꾼다. 이 변환을 맡는 `AiCourseService`를 JUnit 5와 Mockito로 검증했다.

**Mockito**: 진짜 DB 대신 "가짜 저장소"를 만들어 호출 횟수와 반환값을 마음대로 정하는 테스트 도구.

---

## 1. 문제

| 검증 항목 | 수정 전 |
|---|---|
| 추천 0건이면 빈 목록, 저장소 호출 생략 | 통과, 호출 0회 |
| 관광지 2개를 저장소 한 번 호출로 가져오는가 | **실패**: `getReferenceById`가 번호마다 1번씩 총 2회 호출 |
| DB가 3, 7 순서로 돌려줘도 추천 순서 7, 3, 7(반복 방문)을 지키는가 | 통과 |

## 2. 원인

기존 코드는 번호마다 `getReferenceById`를 불렀다. 마트에서 장보기 목록을 들고 **물건 하나 살 때마다 계산대에 따로 줄을 서는 것**과 같다. 관광지가 10개면 저장소 접근도 10번이다.

> 측정 기준: 여기서 센 것은 **저장소 메서드 호출 횟수**다. 실제 MySQL에 나간 SQL 횟수는 이날 측정하지 않았다(미측정). 이후 12-15 일지에서 `findAllById`가 SQL 1번으로 조회하는 것을 확인했다.

## 3. 해결

```java
// 1) 한 번에 읽어서 번호를 키로 보관
Map<Long, PlaceView> placesById = new HashMap<>();
for (Place place : placeRepository.findAllById(ids)) {
    placesById.put(place.getId(), new PlaceView(place.getId(), place.getName(), place.getArea()));
}
// 2) AI가 준 순서대로 다시 조립 (DB 반환 순서는 믿지 않는다)
return ids.stream()
        .map(placesById::get)
        .filter(Objects::nonNull)   // 조회된 번호만 포함
        .toList();
```

- `findAllById`는 `IN` 조건으로 한꺼번에 읽는다. 하지만 **돌려주는 순서는 보장하지 않는다.** 그래서 Map에 담아 두고 원래 번호 목록 순서로 다시 꺼낸다.
- 같은 번호가 두 번 나오면(7, 3, 7) Map에서 두 번 꺼내므로 **왕복 코스(해운대 → 광안리 → 해운대)**가 그대로 유지된다.

### 테스트도 한 번 고쳤다

첫 실행에서는 Mockito 예외가 났다. 가짜 저장소의 반환값을 정하는 도중에 장소 객체를 만들고 있었기 때문이다(테스트 더블 설정 순서 문제). 장소 객체를 먼저 준비한 뒤 반환값을 지정해 **테스트 자체를** 바로잡았다. 제품 코드 결함과 테스트 코드 문제를 구분해 기록하는 습관이 중요하다.

## 4. 테스트

| 검증 항목 | 수정 후 |
|---|---|
| 추천 0건 | 통과, 저장소 호출 0회 |
| 관광지 2개 | 통과, `findAllById` 1회 |
| DB 순서 3, 7 → 추천 순서 7, 3, 7 | 통과 |

세 테스트 모두 통과했고 실패·오류·건너뜀은 0건이었다(JDK 21, Gradle `--offline --rerun-tasks`로 재실행).

```powershell
.\gradlew.bat test --tests com.academy.defectlab.trip.AiCourseLookupTest
```

## 5. 배운 점

1. **목록을 받으면 한 번에 조회한다.** 반복문 안의 조회는 N+1과 같은 냄새다.
2. **IN 조회 결과의 순서는 믿지 않는다.** Map으로 보관하고 원래 순서로 다시 조립한다.
3. **호출 횟수와 SQL 횟수는 다르다.** 무엇을 셌는지 분명히 적어야 다음 측정이 쉬워진다.

## 다음에 해 볼 것

- Hibernate 통계(`generate_statistics`)로 실제 SQL 수를 함께 재기 (12-15에 SQL 1번 확인)
