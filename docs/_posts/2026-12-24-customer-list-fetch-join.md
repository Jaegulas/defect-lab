---
layout: post
title: "join 했는데 왜 또 조회할까: 조건용 join과 fetch join의 차이"
date: 2026-12-24 00:00:00 +0900
categories: debugging
tags: [JPA, fetch join, N+1, 지연 로딩, Hibernate Statistics]
summary: "고객 목록 쿼리는 '내 매장' 조건 때문에 shop과 join 했지만 shop을 가져오지는 않았다. 매장 3곳이면 SQL 4번. join fetch로 바꿔 1번으로 줄인 기록."
source_log: debug/2026-12-24.md
---

> 한 줄 요약: **`join`은 조건을 걸기 위한 것이고, 연관 엔티티를 함께 가져오는 것은 `join fetch`다.**

**지연 로딩(LAZY)**: 연관 엔티티를 처음 쓰는 순간에 따로 조회하는 방식. 그 전까지는 껍데기(프록시)만 들고 있다.
**1차 캐시**: 한 트랜잭션 안에서 이미 읽은 엔티티를 기억해 두는 저장소. 같은 id는 다시 조회하지 않는다.

---

## 1. 문제

`/customers`는 로그인한 사장님 매장의 고객만 보여 준다. 사장님 1명, 매장 3곳, 매장마다 고객 10명을 넣고 Hibernate Statistics로 SQL을 셌다.

| 데이터 | 수정 전 (2회 동일) |
|---|---|
| 매장 3곳, 고객 30명 | **SQL 4번**, 지연 로딩 3번 |
| 고객 없음 | SQL 1번 |

4번 = 고객 목록 1 + 매장 3. 고객이 30명인데 30번이 아니라 3번만 더 나간 이유는 **1차 캐시** 때문이다. 같은 매장의 두 번째 고객부터는 이미 읽은 매장을 다시 쓴다.

## 2. 원인

```java
List<Customer> findByShopOwnerIdOrderByIdAsc(Long ownerId);
// → customer.shop.owner.id = ? 조건 때문에 shop과 join 한다
```

메서드 이름 쿼리는 조건을 걸려고 shop과 join 하지만, **select 대상은 Customer뿐**이다. shop은 여전히 LAZY 프록시로 남는다. 그리고 서비스가 화면용 DTO를 만들 때 매장 이름을 꺼낸다.

```java
new CustomerView(..., c.getShop().getName()); // 여기서 매장마다 select
```

비유하면 "서면점 손님 명단 주세요"라고 해서 명단은 받았는데, 명단에 적힌 매장 이름 칸은 비어 있어서 매장마다 전화해 이름을 물어보는 상황이다.

> ⚠️ 신입이 자주 하는 착각: "쿼리에 join이 있으니 같이 가져왔겠지." 실제로 가져왔는지는 **SQL 수를 세 봐야** 안다.

## 3. 해결

```java
@Query("select c from Customer c join fetch c.shop s where s.owner.id = :ownerId order by c.id asc")
List<Customer> findByShopOwnerIdOrderByIdAsc(@Param("ownerId") Long ownerId);
```

- 조건에 쓰던 join을 그대로 `join fetch`로 바꿨다. 매장까지 한 번에 읽어서 **SQL 1번**이다.
- 고객 1명당 매장은 1곳(`@ManyToOne`)이라 결과 행 수가 늘지 않는다. 나중에 페이징을 붙여도 안전하다.
- 메서드 이름을 유지해서 서비스 코드는 바꾸지 않았다.

> 💡 **Best Practice**: 같은 효과를 `@EntityGraph(attributePaths = "shop")`로도 낼 수 있다. 메서드 이름 쿼리를 그대로 두고 "shop도 같이"만 덧붙이고 싶을 때 편하다.

## 4. 테스트

| 데이터 | 수정 후 (2회 동일) |
|---|---|
| 매장 3곳, 고객 30명 | SQL 1번, 지연 로딩 0번 |
| 정렬·권한 | id 오름차순, 옆집 고객 제외, 번호 가림 |
| 고객 없음 | 빈 목록, SQL 1번 |

전체 **71건 통과, 실패 0건** (2회 동일). 고객 보안 테스트(IDOR 403, 마스킹) 6건도 통과했다. 화면 응답 시간은 **미측정**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*CustomerListQueryCountTest" --tests "*Mission6*"
```

## 5. 배운 점

1. **`join` ≠ `join fetch`.** 조건용 join은 연관 엔티티를 채우지 않는다.
2. **N+1의 N은 "고유한 연관 엔티티 수"**일 수 있다. 1차 캐시 덕분에 30이 아니라 3이었다. 테스트 데이터가 매장 1곳뿐이면 2번이라 놓치기 쉽다.
3. 지연 로딩 횟수는 `Statistics.getEntityFetchCount()`로 직접 셀 수 있다.

## 다음에 해 볼 것

- 같은 쿼리를 `@EntityGraph`로 바꿔 SQL이 똑같이 1번인지 비교
- 고객 상세(`findByIdAndShopOwnerId`)의 SQL 수도 세어 보기
