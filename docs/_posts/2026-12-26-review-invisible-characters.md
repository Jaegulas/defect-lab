---
layout: post
title: "공백 검사를 통과한 빈 리뷰: strip()이 지우지 못하는 보이지 않는 문자들"
date: 2026-12-26 00:00:00 +0900
categories: debugging
tags: [입력 검증, 유니코드, NBSP, ParameterizedTest]
summary: "12-16에 공백만 있는 리뷰를 막았지만, NBSP·폭 없는 공백·한글 채움 문자(ㅤ)·BOM만 넣으면 그대로 저장됐다. 코드 포인트 단위로 '보이는 글자'를 검사하도록 고친 기록."
source_log: debug/2026-12-26.md
---

> 한 줄 요약: **`strip()`과 `isBlank()`가 말하는 "공백"은 사람 눈에 보이는 "빈칸"보다 좁다.**

**코드 포인트**: 유니코드에서 글자 하나에 붙은 번호. 예) `가` = U+AC00, NBSP = U+00A0.
**NBSP(No-Break Space)**: 줄바꿈하지 말라는 뜻의 공백. 웹 문서를 복사하면 자주 섞여 들어온다.

---

## 1. 문제

12-16에 리뷰 내용을 `strip()` 한 뒤 `isEmpty()`면 거절하게 했다. 오늘은 "사람 눈에는 빈칸인데 `strip()`은 지우지 않는 문자"를 넣어 봤다.

| 입력 | 수정 전 (2회 동일) |
|---|---|
| NBSP ×3 (U+00A0) | **저장됨** (길이 3) |
| 폭 없는 공백 ×2 (U+200B) | **저장됨** (길이 2) |
| 한글 채움 문자 ㅤ ×2 (U+3164) | **저장됨** (길이 2) |
| BOM (U+FEFF) | **저장됨** (길이 1) |
| 일반 공백 + 위 문자들 섞음 | **저장됨** (길이 3, 일반 공백만 지워짐) |

다섯 가지 모두 화면에는 **빈 리뷰**로 보인다.

## 2. 원인

- `String.strip()`은 `Character.isWhitespace()`가 true인 문자만 지운다. 그런데 이 메서드는 **NBSP를 일부러 빼고** 공백으로 본다.
- U+200B(폭 없는 공백)와 U+FEFF(BOM)는 공백이 아니라 **서식 문자(FORMAT)**다.
- U+3164(ㅤ)는 유니코드에서 아예 **'글자'**로 분류된다. 게임이나 메신저에서 "빈 닉네임"을 만들 때 쓰는 그 문자다.

비유하면 "빈 종이는 받지 않습니다"라는 규칙이 있는데, 투명 잉크로 쓴 종이는 "뭔가 적혀 있다"며 통과시킨 셈이다.

## 3. 해결

```java
if (!hasVisibleCharacter(trimmed)) {          // 기존: trimmed.isEmpty()
    throw new IllegalArgumentException("리뷰 내용을 입력해 주세요");
}

private static boolean hasVisibleCharacter(String text) {
    return text.codePoints().anyMatch(cp -> !isInvisible(cp));
}

private static boolean isInvisible(int cp) {
    return Character.isWhitespace(cp)
            || Character.isSpaceChar(cp)                    // NBSP 같은 유니코드 공백
            || Character.getType(cp) == Character.FORMAT    // U+200B, U+FEFF
            || cp == 0x3164 || cp == 0x115F || cp == 0x1160 || cp == 0xFFA0; // 한글 채움 문자
}
```

- `chars()`가 아니라 `codePoints()`로 돌아서, 이모지처럼 두 칸(UTF-16)짜리 글자도 한 글자로 본다.
- 오류 문구는 12-16과 같다. 그래서 12-23·12-25에 만든 "수정 화면으로 돌아가 이유와 입력 보여 주기"가 그대로 동작한다.
- **저장 형태는 바꾸지 않았다.** 보이는 글자가 있으면 예전처럼 앞뒤 공백만 지운다.

> 💡 **Best Practice**: 닉네임·제목처럼 "비어 있으면 안 되는" 입력은 공통 검증 도우미나 커스텀 Bean Validation 어노테이션(예: `@VisibleText`)으로 만들어 한곳에서 관리한다. 참고로 `@NotBlank`도 오늘 같은 문자는 막지 못한다(면접 Q1).

## 4. 테스트

같은 검사를 입력만 바꿔 반복하므로 JUnit5 **`@ParameterizedTest` + `@ValueSource`**를 썼다.

```java
@ParameterizedTest(name = "[{index}] {0}")
@ValueSource(strings = {"\u00A0\u00A0\u00A0", "\u200B\u200B", "\u3164\u3164", "\uFEFF", " \u00A0\u200B\u3164 "})
void 보이지_않는_문자만_있는_내용은_수정할_수_없다(String invisible) { ... }
```

| 입력 | 수정 후 (2회 동일) |
|---|---|
| 다섯 가지 모두 | 거절("리뷰 내용을 입력해 주세요"), 원래 내용 유지 |
| `"  맛있어요\u00A0👍  "` | `맛있어요\u00A0👍`로 저장 |

전체 **80건 통과, 실패 0건** (2회 동일). 브라우저에서 직접 붙여넣어 본 확인은 **미확인**이다.

## 5. 배운 점

1. **"빈 값" 검사는 `isBlank()` 하나로 끝나지 않는다.** NBSP·서식 문자·채움 문자를 따로 생각한다.
2. 문자열 검사는 **코드 포인트 단위**로 한다.
3. 같은 규칙에 입력만 다른 경우는 `@ParameterizedTest`로 모아 두면 사례를 계속 늘리기 쉽다.

## 다음에 해 볼 것

- 1000자 길이 검사도 `String.length()`(UTF-16) 대신 코드 포인트 수로 셀지 정하고, DB `VARCHAR(1000)`과 기준이 맞는지 확인하기
