# 🔍 defect-lab · IntelliJ로 따라가는 Java 디버깅 일지

같은 여행지를 두 번 추천받으면 화면에도 두 번 나와야 할까? 이 저장소에서는 이런 질문 하나를 작은 테스트로 만들고, 코드의 어느 줄에서 기대와 실제가 갈리는지 따라갑니다. 실습은 `debug` 브랜치에 쌓고, 날짜별 기록에는 입력값과 수정 전후 결과를 남깁니다.

[날짜별 디버깅 일지](https://github.com/Jaegulas/defect-lab/tree/debug/docs/debug) · [테스트 코드](https://github.com/Jaegulas/defect-lab/tree/debug/src/test/java/com/academy/defectlab) · [실습 커밋](https://github.com/Jaegulas/defect-lab/commits/debug/)

## 🧭 실습은 이렇게 진행합니다

첨부 자습서의 **기대 동작 → 증상 재현 → 중단점 설정 → 변수·식 확인 → 가설 검증과 재실행** 순서를 따릅니다.

| 단계 | IntelliJ에서 할 일 | 일지에 남길 내용 |
| --- | --- | --- |
| 1. 기대 동작 | 입력을 정하고 예상 반환값이나 호출 횟수를 먼저 적습니다. | 같은 입력으로 다시 확인할 수 있는 기준 |
| 2. 증상 재현 | 해당 테스트를 Run으로 실행하고 실패한 단언이나 예외 위치를 찾습니다. | 테스트 이름, 기대값, 실제값 |
| 3. 중단점 설정 | 예외가 발생하면 예외 중단점, 특정 입력에서만 발생하면 조건부 중단점, 계산 흐름을 보려면 줄 중단점을 선택합니다. | 클래스·메서드, 멈출 줄과 선택 이유 |
| 4. 변수·식 확인 | Debug로 실행해 Variables에서 현재 값을 보고 Watches로 변화하는 식을 추적합니다. 필요하면 Evaluate Expression으로 가설을 확인합니다. | 관찰한 입력·중간값과 예상에서 처음 벗어난 지점 |
| 5. 수정 후 재실행 | 원인에 해당하는 코드를 수정하고 같은 입력으로 테스트를 다시 실행합니다. | 수정 전후 차이, 통과한 테스트, 추가로 측정할 항목 |

## 🗺️ 12월 2일 실습 · 관광지 두 곳을 한 번에 읽어도 추천 순서가 유지될까?

기존 서비스는 추천 ID마다 관광지 프록시를 하나씩 요청했습니다. 수정한 서비스는 `findAllById`로 장소를 한꺼번에 받아 ID별로 보관한 뒤, 처음 받은 추천 목록 순서로 결과를 조립합니다.

| 테스트 입력 | 확인한 결과 |
| --- | --- |
| 추천 목록이 비어 있음 | 빈 목록을 반환하고 저장소 호출 0회 |
| 추천 ID가 `[7, 3]` | 저장소 메서드 호출 2회 → 1회, 결과 2건 |
| 추천 ID가 `[7, 3, 7]`, 저장소 반환 순서가 `[3, 7]` | 해운대 → 광안리 → 해운대. 순서와 반복 방문 모두 유지 |

기존 기록은 수정 전 **2/3 통과**, 수정 후 **3/3 통과**입니다. 12월 2일에 JDK 21로 다시 실행해 **3건 통과, 실패·오류 0건**을 확인했습니다. 횟수의 측정 대상은 Mockito 저장소 메서드입니다. 실제 MySQL SQL 횟수는 미측정입니다.

[실험 일지와 중단점 위치](https://github.com/Jaegulas/defect-lab/blob/debug/docs/debug/2026-12-02.md) · [서비스 구현](https://github.com/Jaegulas/defect-lab/blob/debug/src/main/java/com/academy/defectlab/trip/AiCourseService.java) · [테스트 3개](https://github.com/Jaegulas/defect-lab/blob/debug/src/test/java/com/academy/defectlab/trip/AiCourseLookupTest.java)

## ▶️ IntelliJ에서 같은 실험 따라 하기

1. `git clone --branch debug https://github.com/Jaegulas/defect-lab.git`으로 코드를 받습니다. IntelliJ에서 프로젝트 폴더를 열고 Gradle JVM을 JDK 21로 설정합니다.
2. `AiCourseLookupTest`에서 `databaseOrderDoesNotChangeRecommendedRoute`를 찾습니다. `AiCourseService.recommend`의 `return ids.stream()` 줄에 중단점을 걸고 테스트 옆 실행 메뉴에서 **Debug**를 선택합니다.
3. 멈추면 Watches에 `ids`와 `placesById.size()`를 추가합니다. 이 입력에서 기대하는 값은 각각 `[7, 3, 7]`과 `2`입니다. F9로 계속 실행한 뒤 테스트가 확인하는 최종 장소 이름 세 개와 비교합니다.

터미널에서도 같은 세 가지 테스트를 실행할 수 있습니다. 결과 보고서는 `build/reports/tests/test/index.html`에 생성됩니다.

| 환경 | 프로젝트 루트에서 실행 |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat test --tests com.academy.defectlab.trip.AiCourseLookupTest` |
| macOS · Linux | `bash gradlew test --tests com.academy.defectlab.trip.AiCourseLookupTest` |

## 🛠️ 테스트 준비 중 만난 예외

첫 실행에서 Mockito가 `UnfinishedStubbingException`을 냈습니다. 저장소의 반환값을 설정하던 중 다른 mock까지 설정한 것이 원인이었습니다. 장소 mock을 먼저 준비하고 완성된 목록을 저장소의 반환값으로 넘기자, 서비스의 호출 횟수를 검증할 수 있었습니다.
