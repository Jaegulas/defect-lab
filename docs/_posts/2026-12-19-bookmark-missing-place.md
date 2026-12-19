---
layout: post
title: "북마크한 적 없는데 '이미 북마크함'? 넓은 catch가 외래키 오류를 삼킨 이야기"
date: 2026-12-19 00:00:00 +0900
categories: debugging
tags: [Spring Data JPA, getReferenceById, 외래키, 예외 처리, MockMvc]
summary: "없는 관광지를 북마크하면 외래키 위반이 '이미 북마크한 관광지입니다'로 안내됐다. getReferenceById의 동작과 넓게 잡은 예외가 원인이었고, 존재 확인 후 404로 답하게 고쳤다."
source_log: debug/2026-12-19.md
---

> 한 줄 요약: **같은 예외 종류 안에 다른 원인이 섞여 있을 수 있다.** "중복"을 잡으려던 catch가 "없는 관광지"까지 중복으로 안내하고 있었다.

어제(12-18)는 없는 맛집 번호를 404로 고쳤다. 오늘은 비슷한 구조의 관광지 북마크를 확인했는데, 더 헷갈리는 결과가 나왔다.

**외래키(Foreign Key)**: 다른 테이블의 행을 가리키는 컬럼. DB가 "가리키는 행이 실제로 있는지"를 검사한다.

---

## 1. 문제

| 사례 | 수정 전 (2회 동일) |
|---|---|
| 없는 관광지 999999 북마크 | **302, "이미 북마크한 관광지입니다"**, 북마크 0개 |
| 있는 관광지 북마크 | "북마크했습니다" (정상) |
| 같은 관광지 두 번 | "이미 북마크한 관광지입니다" (정상) |

북마크한 적이 없는데 "이미 북마크했다"고 안내한다. 사용자는 화면을 새로고침하며 북마크를 찾게 된다.

## 2. 원인

세 가지가 겹쳤다.

```java
// BookmarkService (수정 전)
Member member = memberRepository.getReferenceById(memberId);
Place place = placeRepository.getReferenceById(placeId);   // ① DB 조회 없이 프록시만 만든다
bookmarkRepository.save(new Bookmark(member, place));       // ② insert 때 외래키 위반
```

```java
// TripController
} catch (IllegalStateException | DataIntegrityViolationException e) {
    redirectAttributes.addFlashAttribute("message", "이미 북마크한 관광지입니다");   // ③ 원인 구분 없이 '중복'으로 안내
}
```

1. `getReferenceById`는 **id만 든 가짜 객체(프록시)**를 돌려준다. 존재 여부를 확인하지 않는다.
2. insert에서 MySQL이 `foreign key constraint fails`(오류 1452)로 거절했다.
3. 12-14에 동시 중복 북마크(유니크 위반)를 안내하려고 `DataIntegrityViolationException`을 잡아 두었는데, **외래키 위반도 같은 예외 종류**라 함께 잡혔다.

비유하면 "이미 접수된 신청서입니다"라는 도장을 "주소가 틀린 신청서"에도 찍은 셈이다.

## 3. 해결

```java
Place place = placeRepository.findById(placeId)
        .orElseThrow(() -> new PlaceNotFoundException(placeId));   // @ResponseStatus(NOT_FOUND)
Member member = memberRepository.getReferenceById(memberId);
bookmarkRepository.save(new Bookmark(member, place));
```

- 관광지는 `findById`로 **존재를 먼저 확인**한다. 없으면 404로 끝나고 insert까지 가지 않는다.
- 회원은 로그인 과정에서 이미 확인된 사용자라 `getReferenceById`를 그대로 썼다.
- 컨트롤러의 `catch`는 그대로 두었다. 동시 중복 요청을 막는 12-14 규칙(`Mission7`)에 여전히 필요하다.

> 💡 **Best Practice**: `getReferenceById`는 "존재가 이미 보장된 id"에만 쓴다. 사용자 입력에서 온 id라면 `findById`로 확인한다. 그리고 `DataIntegrityViolationException`을 잡을 때는 `getMostSpecificCause()`로 원인(유니크인지 외래키인지)을 구분하거나, 애초에 그 예외까지 가지 않도록 앞에서 검사한다.

## 4. 테스트

| 사례 | 수정 후 (2회 동일) |
|---|---|
| 없는 관광지 북마크 | 404, 안내 없음, 북마크 0개 |
| 있는 관광지 북마크 | "북마크했습니다" |
| 같은 관광지 두 번 | "이미 북마크한 관광지입니다" |
| 30건 동시 북마크 (`Mission7`) | 행 1개 |

전체 **55건 통과, 실패 0건** (2회 동일). 북마크 1건당 select 1번이 늘었는데, 실제 쿼리 수는 **미측정**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*BookmarkMissingPlaceTest" --tests "*Mission7*"
```

## 5. 배운 점

1. **`getReferenceById`는 존재를 확인하지 않는다.** 확인은 나중에 DB가 하고, 그 오류는 엉뚱한 곳에서 드러난다.
2. **넓은 catch는 다른 원인까지 삼킨다.** 예외를 잡을 때는 "이 예외가 올 수 있는 이유가 몇 가지인가"를 먼저 센다.
3. **어제 고친 패턴을 비슷한 곳에 다시 적용해 본다.** 같은 구조에는 같은 결함이 숨어 있기 쉽다.

## 다음에 해 볼 것

- `DataIntegrityViolationException`의 원인 코드(1062, 1452)로 안내 문구를 나누는 방법 비교
- 북마크 1건당 SQL 수를 Hibernate Statistics로 실제 측정
