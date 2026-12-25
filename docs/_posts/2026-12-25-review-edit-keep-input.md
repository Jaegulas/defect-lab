---
layout: post
title: "1000자를 넘겼다고 글을 통째로 날리지 마세요: 검증 실패 후 입력 보존"
date: 2026-12-25 00:00:00 +0900
categories: debugging
tags: [PRG, flash, 입력 보존, Thymeleaf, MockMvc]
summary: "검증에 걸려 수정 화면으로 돌아가면 방금 쓴 긴 글 대신 원래 내용이 다시 채워졌다. 12-23 수정의 남은 점을 flash 하나로 고치고, redirect 흐름을 MockMvc로 재현한 기록."
source_log: debug/2026-12-25.md
---

> 한 줄 요약: **"왜 안 되는지" 알려 주는 것만큼 "방금 쓴 것을 지켜 주는 것"도 중요하다.**

**PRG(Post-Redirect-Get)**: 폼 제출(POST) 뒤 바로 다른 주소로 이동(redirect)시켜, 새로고침해도 다시 제출되지 않게 하는 방식.
**flash attribute**: redirect 직후 한 번만 꺼내 쓰고 사라지는 값.

---

## 1. 문제

12-23에 리뷰가 검증(공백, 1000자 초과)에 걸리면 수정 화면으로 돌아가 이유를 보여 주게 고쳤다. 그런데 그 화면의 입력 칸에는 **방금 쓴 글이 아니라 DB의 원래 내용**이 다시 채워졌다. 1079자를 쓴 사람은 80자를 줄이는 대신 **처음부터 다시** 써야 한다.

| 흐름 | 수정 전 (2회 동일) |
|---|---|
| 1079자 제출 → 수정 화면 | 입력 칸에 **"원래 내용"**, flash에는 `error`뿐 |
| 태그가 든 글 제출 → 수정 화면 | 방금 쓴 글 자체가 없음 |
| 처음 열기 | 원래 내용 (정상) |

## 2. 원인

```java
redirectAttributes.addFlashAttribute("error", e.getMessage()); // 이유만 넘김
return "redirect:/reviews/" + id + "/edit";
```

```html
<textarea name="content" th:text="${review.content}"></textarea> <!-- 항상 DB 값 -->
```

- PRG는 redirect를 하므로 **POST 요청에 담겼던 값은 다음 GET에 따라오지 않는다.** 남기고 싶은 값은 직접 flash에 담아야 한다.
- 비유하면 민원 창구에서 "서류 한 칸이 틀렸어요"라고 알려 주면서 작성한 서류를 파쇄기에 넣어 버린 셈이다.

## 3. 해결

```java
redirectAttributes.addFlashAttribute("error", e.getMessage());
redirectAttributes.addFlashAttribute("content", content); // 방금 친 내용도 한 번만 넘긴다
```

```html
<textarea name="content" th:text="${content != null ? content : review.content}"></textarea>
```

- 되돌아왔으면 방금 친 내용, 처음 열었으면 기존 내용을 보여 준다.
- `th:text`라서 되돌린 글 속 태그도 글자로만 출력된다(XSS 방지 유지).

> 💡 **Best Practice**: 입력 칸이 많은 폼이라면 하나씩 flash에 담기보다 **폼 객체(`@ModelAttribute`) + `BindingResult`**로 검증하고, 실패하면 redirect 없이 같은 화면을 바로 렌더링하는 방식을 많이 쓴다. 입력값과 칸별 오류가 자동으로 함께 남는다.

## 4. 테스트

MockMvc는 redirect를 따라가지 않는다. 그래서 **POST 결과의 flash를 다음 GET에 직접 넣어** 브라우저 흐름을 재현했다.

```java
FlashMap flash = posted.getFlashMap();
var follow = get(posted.getResponse().getRedirectedUrl()).with(user("writer@test.com"));
flash.forEach(follow::flashAttr);
```

| 흐름 | 수정 후 (2회 동일) |
|---|---|
| 1079자 제출 → 수정 화면 | 입력 칸에 방금 쓴 글, 원래 내용 없음, "1000자까지" 안내 |
| 태그가 든 글 제출 → 수정 화면 | `&lt;script&gt;…`로 이스케이프되어 표시 |
| 처음 열기 | 원래 내용 |

전체 **74건 통과, 실패 0건** (2회 동일). 브라우저 화면은 **미확인**이다.

> ⚠️ 오늘의 작은 실수: 처음 만든 테스트 글이 989자라서 "1000자 초과" 전제가 성립하지 않았다. 전제를 `assertThat(longText.length()).isGreaterThan(1000)`으로 먼저 검사해 둔 덕분에 바로 알아챘다. **테스트 데이터도 검증 대상**이다.

## 5. 배운 점

1. 검증 실패 응답에는 **이유 + 사용자가 입력한 값**이 함께 있어야 한다.
2. PRG에서는 redirect 뒤에 요청 값이 사라진다. 남길 값은 flash로 직접 넘긴다.
3. redirect 흐름은 **flash를 다음 요청에 넣어** 테스트할 수 있다.

## 다음에 해 볼 것

- 리뷰 수정 폼을 `@ModelAttribute` 폼 객체 + `BindingResult`로 바꿔 redirect 없는 방식과 비교
