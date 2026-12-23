---
layout: post
title: "검증은 만들었는데 사용자는 오류 화면을 봤다: 리뷰 수정 입력 예외를 안내로 바꾸기"
date: 2026-12-23 00:00:00 +0900
categories: debugging
tags: [예외 처리, 입력 검증, PRG, flash, MockMvc]
summary: "12-16에 넣은 리뷰 내용 검증 예외를 컨트롤러가 받지 않아, 공백·1000자 초과 저장이 안내 대신 요청 실패로 끝났다. MockMvc 테스트로 재현하고 수정 화면으로 돌려보내 이유를 보여 주도록 고친 기록."
source_log: debug/2026-12-23.md
---

> 한 줄 요약: **검증 규칙을 만드는 것과, 그 실패를 사용자에게 보여 주는 것은 별개의 일이다.** 둘 다 테스트해야 한다.

**flash attribute**: redirect 직후 요청에서 한 번만 꺼내 쓰고 사라지는 값. "저장 실패 이유"처럼 한 번 보여 줄 메시지에 쓴다.
**MockMvc**: 서버를 띄우지 않고 컨트롤러에 가짜 HTTP 요청을 보내는 스프링 테스트 도구.

---

## 1. 문제

12-16에 `Review.edit()`가 공백이나 1000자 초과 내용을 `IllegalArgumentException`으로 거절하게 했다. 서비스 테스트는 통과했다. 그런데 **화면에서 저장을 누르면 어떻게 될까?** 오늘은 그걸 MockMvc로 확인했다.

| 요청 | 기대 | 수정 전 (2회 동일) |
|---|---|---|
| 공백만 제출 | 수정 화면으로 돌아가 "리뷰 내용을 입력해 주세요" | **`ServletException`** (원인 `IllegalArgumentException`) |
| 1001자 제출 | 수정 화면으로 돌아가 "1000자까지" 안내 | **`ServletException`** |
| 수정 화면에 오류 문구 | 보임 | **표시할 칸이 없음** |
| 정상 내용 | 맛집 상세로 이동 | 통과 |

MockMvc는 아무도 잡지 않은 예외를 테스트로 그대로 던진다. 실제 서버라면 Spring Boot 기본 오류 처리로 **500 오류 화면**이 나왔을 것이다(추정, 실제 서버 응답은 미확인).

## 2. 원인

```java
@PostMapping("/reviews/{id}/edit")
public String edit(@PathVariable Long id, @RequestParam String content, ...) {
    Long loginMemberId = memberService.idOf(user.getUsername());
    Long storeId = reviewService.edit(id, loginMemberId, content); // 여기서 IllegalArgumentException
    return "redirect:/stores/" + storeId;
}
```

- 검증은 엔티티에 있지만, **예외를 받아 사용자에게 보여 주는 코드가 없다.** 프로젝트에 `@ControllerAdvice`도 없다.
- 같은 프로젝트의 찜·북마크는 이미 `try-catch` + flash + redirect로 "이미 찜한 맛집입니다"를 보여 준다. **리뷰 수정만 빠져 있었다.**
- 비유하면 매표소 직원이 "이 표는 안 돼요"라고 판단까지는 했는데, 손님에게 말해 주지 않고 셔터를 내려 버린 셈이다.

> ⚠️ 신입이 자주 하는 실수: 서비스·엔티티 단위 테스트만 통과하면 끝났다고 생각하는 것. **사용자가 실제로 보는 것은 컨트롤러 응답**이다.

## 3. 해결

```java
Long loginMemberId = memberService.idOf(user.getUsername());
try {
    Long storeId = reviewService.edit(id, loginMemberId, content);
    return "redirect:/stores/" + storeId;
} catch (IllegalArgumentException e) {
    // 고칠 수 있는 입력 실수 → 수정 화면으로 돌려보내고 이유를 한 번만(flash) 보여 준다
    redirectAttributes.addFlashAttribute("error", e.getMessage());
    return "redirect:/reviews/" + id + "/edit";
}
```

```html
<div class="alert alert-danger py-2" th:if="${error}" th:text="${error}">오류</div>
```

- `try`는 **`reviewService.edit()`만** 감쌌다. `memberService.idOf()`의 "회원이 없습니다"도 같은 `IllegalArgumentException`이지만 사용자 입력 실수가 아니라서 잡지 않는다.
- 서비스 트랜잭션은 런타임 예외로 롤백되고, 검증이 값 대입보다 먼저라 DB 내용은 그대로다.
- 남의 리뷰 수정 403(12-11)은 그대로다.

> 💡 **Best Practice**: 화면이 많아지면 컨트롤러마다 `try-catch`를 두기보다 `@ControllerAdvice` + 전용 예외(예: `InvalidInputException`)로 모은다. 다만 화면마다 "어디로 돌려보낼지"가 다르면 오늘처럼 컨트롤러에서 처리하는 편이 더 단순하다.

## 4. 테스트

| 요청 | 수정 후 (2회 동일) |
|---|---|
| 공백만 제출 | 302 → `/reviews/{id}/edit`, flash `error`, 내용 유지 |
| 1001자 제출 | 302 → `/reviews/{id}/edit`, 내용 유지 |
| 수정 화면에 오류 문구 | 보임 |
| 정상 내용 | 맛집 상세로 이동, 앞뒤 공백 제거 |

전체 **68건 통과, 실패 0건** (2회 동일). 브라우저 화면은 **미확인**이다.

```powershell
.\gradlew.bat cleanTest test --tests "*ReviewEditInvalidInputTest" --tests "*Mission4*"
```

## 5. 배운 점

1. **검증 규칙 테스트와 화면 응답 테스트는 따로 필요하다.** 오늘 결함은 12-16 수정의 빈틈이었다.
2. **사용자가 고칠 수 있는 실수는 500이 아니라 안내로** 돌려준다.
3. 같은 프로젝트 안의 **다른 화면 처리 방식과 맞추면** 수정이 작고 일관된다.

## 다음에 해 볼 것

- 되돌아간 화면에 **원래 내용이 아니라 사용자가 방금 친 내용**을 채워 주기(지금은 1000자 넘게 쓴 글이 사라진다)
- `@ControllerAdvice`로 화면용 공통 예외 처리를 만들고 오늘 `try-catch`와 비교
