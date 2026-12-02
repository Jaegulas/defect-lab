# 🔍 defect-lab | 이재준의 Java 디버깅 일지

Java 백엔드 코드를 읽고, 의심되는 동작을 작은 테스트로 재현한 뒤 수정 전후를 기록합니다. 매일의 코드는 하나의 `debug` 브랜치에 쌓고, 각 실험은 날짜별 일지에서 찾아볼 수 있습니다.

**[📚 날짜별 일지](https://github.com/Jaegulas/defect-lab/tree/debug/docs/debug) · [🧪 테스트 코드](https://github.com/Jaegulas/defect-lab/tree/debug/src/test/java/com/academy/defectlab) · [📜 변경 이력](https://github.com/Jaegulas/defect-lab/commits/debug/)**

## 🧭 디버깅은 이렇게 진행합니다

```mermaid
flowchart LR
    A["기대하는 동작 정하기"] --> B["작은 입력으로 테스트"]
    B --> C["실제 결과와 원인 확인"]
    C --> D["코드 수정"]
    D --> E["같은 테스트로 전후 비교"]
    E --> F["날짜별 일지에 기록"]
```

## 🗺️ 첫 실험 · AI가 추천한 여행 순서 지키기

추천 코스가 **7번 → 3번 → 7번**이라면, DB에서 장소가 **3번, 7번** 순서로 돌아와도 화면에는 원래 코스가 보여야 합니다. 기존 코드는 추천 순서대로 장소를 하나씩 조회했습니다. 한꺼번에 읽도록 바꾸면서 순서와 반복 방문도 함께 검증했습니다.

| 확인한 동작 | 수정 전 | 수정 후 |
| --- | --- | --- |
| 추천이 비었을 때 | 빈 목록, 저장소 호출 0회 | 빈 목록, 저장소 호출 0회 |
| 관광지 두 곳을 읽을 때 | ID별로 2회 호출 | `findAllById`로 1회 호출 |
| DB가 추천과 다른 순서로 반환할 때 | 추천 순서와 반복 방문 유지 | 추천 순서와 반복 방문 유지 |

**테스트 2/3 통과 → 3/3 통과.** 호출 횟수는 Mockito로 관찰한 저장소 메서드 호출 기준입니다. 조회 결과를 ID별로 보관한 뒤 원래 추천 목록을 순회하는 구현과 테스트를 함께 볼 수 있습니다.

[2026-12-02 실험 일지](https://github.com/Jaegulas/defect-lab/blob/debug/docs/debug/2026-12-02.md) · [서비스 구현](https://github.com/Jaegulas/defect-lab/blob/debug/src/main/java/com/academy/defectlab/trip/AiCourseService.java) · [회귀 테스트 3개](https://github.com/Jaegulas/defect-lab/blob/debug/src/test/java/com/academy/defectlab/trip/AiCourseLookupTest.java)

## ▶️ 내 PC에서 같은 테스트 실행하기

JDK 21과 Git을 준비한 뒤 터미널에서 실습 브랜치를 내려받습니다. 이 테스트는 Mockito로 저장소를 대체하므로 별도 DB 설정 없이 실행할 수 있습니다.

```shell
git clone --branch debug https://github.com/Jaegulas/defect-lab.git
cd defect-lab
```

| 실행 환경 | 프로젝트 폴더에서 입력할 명령 |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat test --tests com.academy.defectlab.trip.AiCourseLookupTest` |
| macOS · Linux | `./gradlew test --tests com.academy.defectlab.trip.AiCourseLookupTest` |

실행 후 `build/reports/tests/test/index.html`을 열면 각 테스트의 통과 여부와 실패 원인을 확인할 수 있습니다.

## 🛠️ 실험 중 만난 문제

첫 실행에서는 서비스 코드를 검증하기 전에 Mockito의 `UnfinishedStubbingException`이 발생했습니다. 저장소의 반환값을 설정하는 도중 다른 mock의 동작까지 설정한 것이 원인이었습니다. 장소 객체를 먼저 준비하고 그 목록을 반환값으로 넘기자, 실제로 비교하려던 저장소 호출 횟수를 확인할 수 있었습니다.
