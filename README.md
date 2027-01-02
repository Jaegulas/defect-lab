<div align="center">

# 🐞 defect-lab

**Spring Boot 서비스의 결함을 테스트로 재현하고, 원인을 찾아 고치는 디버깅 실습 저장소**

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4-6DB33F?logo=springboot&logoColor=white)
![JPA](https://img.shields.io/badge/Spring%20Data%20JPA-59666C?logo=hibernate&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-6DB33F?logo=springsecurity&logoColor=white)
![JUnit5](https://img.shields.io/badge/JUnit-5-25A162?logo=junit5&logoColor=white)

[📝 블로그](https://jaegulas.github.io/defect-lab/) · [🎤 모의 면접](https://jaegulas.github.io/defect-lab/interview/) · [📂 디버깅 일지](docs/debug) · [🧪 테스트 코드](src/test/java/com/academy/defectlab)

</div>

---

## 📌 이 저장소는

매일 한두 가지 결함(동시성, N+1, 보안, 외부 API)을 골라 아래 순서로 연습해요.

| 단계 | 하는 일 |
| :---: | --- |
| **1. 재현** | 기대 동작을 정하고, 실패하는 테스트로 결함을 드러낸다 |
| **2. 원인** | IntelliJ 중단점으로 입력과 중간값을 비교해 원인을 찾는다 |
| **3. 해결** | 최소한의 수정으로 고치고, 경계 사례 테스트를 더한다 |
| **4. 기록** | 같은 테스트를 2회 실행해 결과를 확인하고 일지·블로그로 남긴다 |

## 🗂️ 디버깅 기록

<!-- debug-records: 새 일지는 표 맨 위에 한 줄 추가. 블로그 글을 올리면 그 날짜의 '블로그' 칸을 링크로 바꾼다 -->
| 날짜 | 주제 | 분류 | 테스트 | 일지 | 블로그 |
| :---: | --- | :---: | --- | :---: | :---: |
| 01-02 | 관광지 목록마다 날씨 API 반복 호출 (캐시 없음) | 성능 · 외부 API | `WeatherCallCountTest` | [보기](docs/debug/2027-01-02.md) | [읽기](https://jaegulas.github.io/defect-lab/2027/01/02/weather-call-cache/) |
| 01-01 | 여러 줄 리뷰가 상세 화면에서 한 줄로 보임 (white-space) | 화면 | `ReviewLineBreakDisplayTest` | [보기](docs/debug/2027-01-01.md) | [읽기](https://jaegulas.github.io/defect-lab/2027/01/01/review-linebreak-display/) |
| 12-31 | 줄바꿈 있는 리뷰가 1000자 전에 거절 (CRLF 2글자) | 입력 검증 | `ReviewLineBreakLengthTest` | [보기](docs/debug/2026-12-31.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/31/review-crlf-length/) |
| 12-30 | AI 추천 코스 개수 상한 없음 (5000곳 조회·표시) | 외부 입력 검증 | `AiCourseSizeLimitTest` | [보기](docs/debug/2026-12-30.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/30/ai-course-size-limit/) |
| 12-29 | 로그인 후 원래 화면 대신 항상 맛집 목록 (SavedRequest 무시) | 보안 설정 | `LoginRedirectTest` | [보기](docs/debug/2026-12-29.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/29/login-saved-request/) |
| 12-28 | 날씨 API 한글 깨짐·HTML 노출 (Content-Type·charset) | 외부 API | `WeatherContentTypeTest` | [보기](docs/debug/2026-12-28.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/28/weather-content-type/) |
| 12-27 | 이모지 섞인 리뷰가 1000자 초과로 거절 (길이 단위) | 입력 검증 · 유니코드 | `ReviewContentLengthUnitTest` | [보기](docs/debug/2026-12-27.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/27/review-length-code-points/) |
| 12-26 | 보이지 않는 문자만 있는 리뷰 저장 | 입력 검증 · 유니코드 | `ReviewInvisibleContentTest` | [보기](docs/debug/2026-12-26.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/26/review-invisible-characters/) |
| 12-25 | 리뷰 수정 실패 후 입력 내용 유실 | 사용성 · 화면 | `ReviewEditKeepInputTest` | [보기](docs/debug/2026-12-25.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/25/review-edit-keep-input/) |
| 12-24 | 고객 목록 매장별 추가 조회 (조건용 join ≠ fetch join) | 성능 · JPA | `CustomerListQueryCountTest` | [보기](docs/debug/2026-12-24.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/24/customer-list-fetch-join/) |
| 12-23 | 리뷰 수정 입력 검증 실패가 오류 화면으로 | 예외 처리 · 화면 | `ReviewEditInvalidInputTest` | [보기](docs/debug/2026-12-23.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/23/review-edit-validation-feedback/) |
| 12-22 | AI 호출 중 DB 커넥션 점유 (트랜잭션 경계) | 트랜잭션 · 외부 API | `AiCallTransactionBoundaryTest` | [보기](docs/debug/2026-12-22.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/22/ai-call-outside-transaction/) |
| 12-21 | 리뷰 목록 @ManyToOne EAGER N+1 | 성능 · JPA | `ReviewListQueryCountTest` | [보기](docs/debug/2026-12-21.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/21/review-eager-n-plus-one/) |
| 12-20 | 날씨 API 빈 성공 응답 처리 | 외부 API | `WeatherEmptyResponseTest` | [보기](docs/debug/2026-12-20.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/20/weather-empty-response/) |
| 12-19 | 없는 관광지 북마크 안내 오류 · 404 | 예외 처리 | `BookmarkMissingPlaceTest` | [보기](docs/debug/2026-12-19.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/19/bookmark-missing-place/) |
| 12-18 | 없는 맛집 번호 요청 404 처리 | 예외 처리 | `StoreNotFoundTest` | [보기](docs/debug/2026-12-18.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/18/store-not-found-404/) |
| 12-17 | 포인트 사용 금액 0·음수 검증 | 입력 검증 | `PointAmountValidationTest` | [보기](docs/debug/2026-12-17.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/17/point-amount-validation/) |
| 12-16 | 리뷰 수정 내용 공백·길이 검증 (12-17 보충) | 입력 검증 | `ReviewContentValidationTest` | [보기](docs/debug/2026-12-16.md) | — |
| 12-15 | AI 코스 추천 null 응답 · 경계 사례 | 예외 처리 | `Mission8` | [보기](docs/debug/2026-12-15.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/15/ai-course-null-response/) |
| 12-14 | 북마크 동시 중복 저장 · 날씨 API 무한 대기 | 동시성 · 외부 API | `Mission7` `Mission9` | [보기](docs/debug/2026-12-14.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/14/bookmark-race-weather-timeout/) |
| 12-11 | 리뷰 수정 IDOR · 리뷰 출력 XSS | 보안 | `Mission4` | [보기](docs/debug/2026-12-11.md) | — |
| 12-09 | 고객 상세 IDOR · 전화번호 원본 노출 | 보안 | `Mission6` | [보기](docs/debug/2026-12-09.md) | — |
| 12-08 | 쿠폰 동시 사용 시 중복 사용 | 동시성 | `Mission5` | [보기](docs/debug/2026-12-08.md) | — |
| 12-07 | 맛집 목록 조회 SQL 실행 횟수 (N+1) | 성능 | `Mission1` | [보기](docs/debug/2026-12-07.md) | — |
| 12-04 | 포인트 동시 사용 시 갱신 손실 | 동시성 | `Mission3` | [보기](docs/debug/2026-12-04.md) | — |
| 12-03 | 추천 관광지 누락 처리 | 예외 처리 | `AiCourseLookupTest` | [보기](docs/debug/2026-12-03.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/16/ai-course-missing-places/) |
| 12-02 | AI 여행 코스 관광지 조회 | 조회 | `AiCourseLookupTest` | [보기](docs/debug/2026-12-02.md) | [읽기](https://jaegulas.github.io/defect-lab/2026/12/16/ai-course-batch-lookup/) |

## 🚀 실행 방법

**JDK 21**이 필요해요. IntelliJ에서는 *Settings → Gradle → Gradle JVM*도 JDK 21로 맞춰 주세요.

```powershell
git clone https://github.com/Jaegulas/defect-lab.git
cd defect-lab
.\gradlew.bat test          # Windows
```

```bash
bash gradlew test           # macOS · Linux
```

특정 결함만 확인하려면 테스트 이름으로 골라 실행해요.

```powershell
.\gradlew.bat cleanTest test --tests "*Mission7*"
```

## 📁 폴더 구조

```text
defect-lab
├─ src/main/java/com/academy/defectlab
│  ├─ store/    맛집 · 찜 (N+1, 동시성)
│  ├─ trip/     관광지 · 북마크 · 날씨 · AI 코스
│  ├─ crm/      매장 고객 · 쿠폰 (IDOR, 동시성)
│  ├─ review/   리뷰 (IDOR, XSS)
│  └─ member/   회원 · 로그인
├─ src/test/java/...   Mission1~9 결함 재현 테스트
└─ docs/
   ├─ debug/      날짜별 디버깅 일지 (원본)
   ├─ _posts/     블로그 글
   └─ interview/  모의 면접 문항
```
