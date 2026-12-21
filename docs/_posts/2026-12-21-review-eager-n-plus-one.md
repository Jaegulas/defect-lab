---
layout: post
title: "fetch를 안 적었을 뿐인데 SQL 12번: @ManyToOne 기본값 EAGER의 함정"
date: 2026-12-21 00:00:00 +0900
categories: debugging
tags: [JPA, N+1, FetchType, fetch join, Hibernate Statistics]
summary: "다른 엔티티는 모두 LAZY인데 Review만 fetch를 생략해 EAGER였다. 작성자 10명 리뷰 조회가 SQL 12번이었고, LAZY + 작성자 fetch join으로 1번으로 줄인 기록."
source_log: debug/2026-12-21.md
---

> 한 줄 요약: **`@ManyToOne`은 아무것도 안 적으면 EAGER다.** 그리고 EAGER는 "한 번에 가져온다"가 아니라, JPQL에서는 "나중에 하나씩 더 가져온다"가 되기 쉽다.

defect-lab의 `@ManyToOne`을 모아 보니 쿠폰, 매장, 고객, 찜, 북마크는 모두 `fetch = FetchType.LAZY`였다. **`Review`만 fetch를 적지 않았다.** 규칙이 한 곳만 다르면 그곳을 의심해 볼 만하다.

**N+1 문제**: 목록 1번 조회 뒤 항목마다 1번씩(N번) 추가 조회가 나가는 현상.

---

## 1. 문제

Hibernate Statistics로 리뷰 목록 조회의 SQL 수를 셌다.

| 데이터 | 수정 전 SQL (2회 동일) |
|---|---|
| 작성자 10명, 리뷰 10개 | **12번** |
| 작성자 1명, 리뷰 5개 | **3번** |
| 리뷰 없음 | 1번 |

12번 = 리뷰 목록 1 + 맛집 1 + 작성자 10. 작성자가 늘어날수록 SQL도 늘어난다.

## 2. 원인

```java
@ManyToOne                       // fetch 생략 → 기본값 EAGER
@JoinColumn(name = "member_id")
private Member writer;
```

- JPA 명세에서 `@ManyToOne`·`@OneToOne`의 기본 fetch는 **EAGER**, `@OneToMany`·`@ManyToMany`는 **LAZY**다.
- `findByStoreIdOrderByIdDesc` 같은 JPQL 쿼리는 EAGER 설정을 SQL에 반영하지 않는다. **리뷰만 먼저 가져온 뒤**, Hibernate가 EAGER 약속을 지키려고 **맛집과 작성자를 하나씩 추가로 조회**한다.
- 같은 작성자는 1차 캐시에 이미 있어 다시 조회하지 않는다. 그래서 작성자 1명일 때는 3번이었다.

비유하면 "도시락에 반찬은 꼭 같이 넣어 주세요"라고 해 뒀더니, 도시락을 먼저 받고 반찬은 한 칸씩 따로 배달받는 상황이다.

## 3. 해결

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "store_id")
private Store store;

@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "member_id")
private Member writer;
```

```java
@Query("select r from Review r join fetch r.writer where r.store.id = :storeId order by r.id desc")
List<Review> findByStoreIdOrderByIdDesc(@Param("storeId") Long storeId);
```

- 연관관계는 **LAZY가 기본**이 되도록 명시했다.
- 화면에 필요한 작성자 닉네임만 `join fetch`로 함께 가져온다.
- 맛집은 id만 쓴다. LAZY 프록시는 id를 이미 알고 있어서 `getId()`에 추가 조회가 없다.
- 메서드 이름을 유지해 서비스 코드는 바꾸지 않았다.

> 💡 **Best Practice**: "모든 `@ManyToOne`에 `fetch = LAZY`"를 팀 규칙으로 두고, 필요한 곳에서만 `join fetch`나 `@EntityGraph(attributePaths = "writer")`를 쓴다. 그리고 오늘처럼 **SQL 수를 테스트로 고정**하면, 누가 실수로 연관관계를 추가해도 바로 알아챌 수 있다.

## 4. 테스트

| 데이터 | 수정 후 SQL (2회 동일) |
|---|---|
| 작성자 10명, 리뷰 10개 | 1번, 최신순 |
| 작성자 1명, 리뷰 5개 | 1번, 최신순 |
| 리뷰 없음 | 1번, 빈 목록 |

전체 **62건 통과, 실패 0건** (2회 동일). 리뷰 수정(12-11)과 XSS 출력 테스트도 그대로 통과했다. 화면 응답 시간은 **미측정**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*ReviewListQueryCountTest" --tests "*Mission4*"
```

## 5. 배운 점

1. **`@ManyToOne`은 기본이 EAGER다.** 항상 LAZY를 명시한다.
2. **EAGER로 N+1을 막을 수 없다.** 필요한 연관만 쿼리에서 `join fetch`한다.
3. **프로젝트 안에서 규칙이 한 곳만 다르면 거기를 먼저 본다.** 오늘 결함은 "다른 파일과 비교"해서 찾았다.

## 다음에 해 볼 것

- `@EntityGraph`로 같은 결과를 내 보고 `join fetch`와 비교
- `spring.jpa.open-in-view=false`로 끄고 LAZY 접근이 서비스 밖에서 깨지는 곳이 있는지 확인
