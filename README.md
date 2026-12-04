# defect-lab · Java 디버깅 실습

Java 서비스의 동작을 작은 테스트로 재현하고 입력값, 중단점, 검증 결과를 기록합니다. 실습 코드와 날짜별 기록은 `debug` 브랜치에 있습니다.

- [날짜별 디버깅 일지](https://github.com/Jaegulas/defect-lab/tree/debug/docs/debug)
- [테스트 코드](https://github.com/Jaegulas/defect-lab/tree/debug/src/test/java/com/academy/defectlab)
- [실습 커밋](https://github.com/Jaegulas/defect-lab/commits/debug/)

## 실습 흐름

기대 동작을 정하고 테스트로 재현합니다. IntelliJ에서 중단점을 걸어 입력과 중간값을 비교한 뒤, 같은 입력으로 다시 실행해 결과를 확인합니다.

## 실행 방법

JDK 21을 사용합니다. IntelliJ에서는 Gradle JVM도 JDK 21로 설정합니다.

~~~powershell
git clone --branch debug https://github.com/Jaegulas/defect-lab.git
cd defect-lab
.\gradlew.bat test
~~~

macOS와 Linux에서는 `bash gradlew test`를 실행합니다.
