---
layout: post
title: "로그인했더니 엉뚱한 화면으로: defaultSuccessUrl의 두 번째 인자"
date: 2026-12-29 00:00:00 +0900
categories: debugging
tags: [Spring Security, 로그인, SavedRequest, MockMvc]
summary: "고객 목록을 열려다 로그인하면 늘 맛집 목록으로 갔다. defaultSuccessUrl(\"/stores\", true)의 alwaysUse=true가 저장된 원래 요청을 버린 탓이었고, 인자 하나를 빼서 고친 기록."
source_log: debug/2026-12-29.md
---

> 한 줄 요약: **`defaultSuccessUrl(url, true)`의 `true`는 "원래 가려던 곳은 무시하라"는 뜻이다.**

**SavedRequest**: 로그인 화면으로 보내기 직전에 스프링 시큐리티가 세션에 적어 두는 "원래 요청" 메모.
**alwaysUse**: `defaultSuccessUrl`의 두 번째 인자. true면 로그인 성공 후 항상 기본 주소로 보낸다.

---

## 1. 문제

동료가 보낸 "이 고객 좀 봐 주세요" 링크를 눌렀다고 해 보자. 로그인 화면이 뜨고, 로그인하면 **고객 화면이 아니라 맛집 목록**이 나온다. 링크를 다시 찾아 눌러야 한다.

MockMvc로 실제 로그인(`POST /login`)을 거쳐 확인했다.

| 로그인 전에 한 일 | 기대 이동 | 수정 전 (2회 동일) |
|---|---|---|
| `GET /customers` → 로그인 화면 | `/customers` | **`/stores`** |
| 바로 로그인 | `/stores` | `/stores` |
| `POST /stores/1/zzim`(찜) → 로그인 화면 | `/stores` | `/stores` |

## 2. 원인

```java
.formLogin(form -> form
        .defaultSuccessUrl("/stores", true)   // ← 두 번째 인자 true
        .permitAll())
```

로그인 성공 후 이동은 `SavedRequestAwareAuthenticationSuccessHandler`가 정한다. 원래는 세션의 SavedRequest를 꺼내 그곳으로 보내는데, `alwaysUse = true`면 **메모를 읽지도 않고** 기본 주소로 보낸다. 로그에서도 `GET /customers → 302 /login`까지는 정상, 로그인 뒤 `302 /stores`였다. 메모는 적혔지만 쓰이지 않은 것이다.

비유하면 호텔 프런트가 "체크인 끝나면 어디로 안내할까요?"를 받아 적어 놓고, 손님이 누구든 로비로만 안내한 셈이다.

## 3. 해결

```java
.formLogin(form -> form
        .defaultSuccessUrl("/stores")          // alwaysUse를 빼면 저장된 요청이 있을 때 그곳으로 간다
        .permitAll())
```

- 저장된 요청이 **없을 때만** `/stores`로 간다.
- 스프링 시큐리티는 **GET만 저장**한다. 그래서 찜(POST) 같은 요청은 로그인 뒤 다시 실행되지 않는다. 세 번째 사례가 이를 확인한다.
- 저장되는 주소는 서버가 직접 받은 우리 앱의 요청뿐이다. 그래서 외부 주소로 튕기는 open redirect 걱정은 없다.

> 💡 **Best Practice**: 로그인 후 이동은 직접 `?redirect=` 파라미터를 만들어 처리하기보다 스프링 시큐리티의 **RequestCache**에 맡긴다. 꼭 파라미터를 써야 한다면 "우리 도메인의 상대 경로만 허용"하는 검사를 붙인다.

## 4. 테스트

| 로그인 전에 한 일 | 수정 후 (2회 동일) |
|---|---|
| `GET /customers` | `http://localhost/customers?continue` |
| 바로 로그인 | `/stores` |
| `POST /stores/1/zzim` | `/stores` |

`?continue`는 스프링 시큐리티 6이 "저장된 요청으로 돌아가는 중"이라는 표시로 붙이는 값이다. 경로는 `/customers` 그대로다. 전체 **89건 통과, 실패 0건**(2회 동일). 실제 브라우저로는 **미확인**이다.

> 🙋 **신입이 자주 하는 실수**: 로그인 테스트를 `with(user(...))`로만 쓰면 로그인 필터를 아예 거치지 않아 이런 버그를 못 잡는다. 오늘은 실제 `POST /login`을 보내 성공 핸들러까지 지나가게 했다.

## 5. 배운 점

1. 설정 메서드의 **boolean 인자**는 이름이 안 보여 실수하기 쉽다. 문서에서 뜻을 꼭 확인한다.
2. 로그인 흐름은 **"어디서 왔는가"**에 따라 사례를 나눠 테스트한다. 보호 화면, 바로 로그인, POST.
3. 인증 테스트에는 **가짜 사용자 주입**과 **실제 로그인 요청** 두 가지가 있다. 무엇을 검증하고 싶은지에 맞춰 고른다.

## 다음에 해 볼 것

- 브라우저 개발자 도구가 자동으로 보내는 요청(`/.well-known/...`)이 SavedRequest로 저장돼 로그인 뒤 엉뚱한 주소로 가는지 실제 브라우저로 확인하기
