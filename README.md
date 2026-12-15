# defect-lab · Java 디버깅 실습

Java 서비스의 동작을 작은 테스트로 재현하고 입력값, 중단점, 검증 결과를 기록합니다.

- 📝 [디버깅 블로그](https://jaegulas.github.io/defect-lab/): 일지를 문제 → 원인 → 해결 → 테스트 순서로 다시 쓴 글
- 🎤 [모의 면접 보관함](https://jaegulas.github.io/defect-lab/interview/): 이 저장소 코드로 받은 꼬리 질문과 채점 기록
- [날짜별 디버깅 일지](https://github.com/Jaegulas/defect-lab/tree/main/docs/debug)
- [테스트 코드](https://github.com/Jaegulas/defect-lab/tree/main/src/test/java/com/academy/defectlab)
- [실습 커밋](https://github.com/Jaegulas/defect-lab/commits/main/)

## 블로그 글

<!-- blog-list: 새 글은 이 목록 맨 위에 추가 -->
- 2026-12-14 · [동시에 누른 북마크 10개, 5초 멈춘 화면: 경쟁 상태와 외부 API 타임아웃 잡기](https://jaegulas.github.io/defect-lab/2026/12/14/bookmark-race-weather-timeout/)

## 실습 흐름

기대 동작을 정하고 테스트로 재현합니다. IntelliJ에서 중단점을 걸어 입력과 중간값을 비교한 뒤, 같은 입력으로 다시 실행해 결과를 확인합니다.

## 실행 방법

JDK 21을 사용합니다. IntelliJ에서는 Gradle JVM도 JDK 21로 설정합니다.

~~~powershell
git clone https://github.com/Jaegulas/defect-lab.git
cd defect-lab
.\gradlew.bat test
~~~

macOS와 Linux에서는 `bash gradlew test`를 실행합니다.
