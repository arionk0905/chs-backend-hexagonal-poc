# C-04 구구단 게임 개발 결과
- IMPLEMENT / MOCK / 2026-12-23 KST
- 설계: B-12 v0.1 및 [승인 보완](approved-design-addendum.md); Skill 94ce3d92ce276183bb5632c8eec5e139eaece027
- 프로젝트: GitHub main ee1eccf805c226f2cd10144db69cd97ccad3b45c; 직접 clone TLS 실패로 GitHub API에서 35개 파일 재구성, blob 해시 대조, 별도 로컬 Git 스냅샷 사용.
- 승인: 사용자 "모두 승인하고 진행"; 합성 U-01/02, 기존 API·DB·빌드 설정 변경 없음, main 병합·운영 호출·배포 금지.
- 상태: 소스/테스트 작성 완료, 도메인·서비스·메모리 핵심 검증 PASS (제한적), Spring 빌드/HTTP/회귀 BLOCKED, 독립 QA NOT_RUN.

## 구현 및 추적
| U/R | 코드 위치 (src/main/java/com/chs/channel/) | 상태 |
| --- | --- | --- |
| U-01 / R-01,02,03,05 | multiplication/application/GameService.start; domain/Game.start, Question; memory/InMemoryGameStore.create; web/GameController.start | 작성 완료 |
| U-02 / R-03,04,05,06 | multiplication/domain/Game.submit, AnswerResult; application/GameService.submit; memory/InMemoryGameStore.update; web/GameController.submit | 작성 완료 |
| 공통 | config/MultiplicationConfiguration; multiplication/application/port/in 및 port/out; InMemoryGameStore.removeExpired; GameController의 ProblemDetail 확장 | 작성 완료 |

## 검증 추적
테스트 위치: src/test/java/com/chs/channel/multiplication/. JDK만 사용하는 MultiplicationCoreChecks.main을 직접 실행했다. MultiplicationCoreTest 및 MultiplicationApiTest는 Gradle/JUnit 실행 대기.
| Q | 검증 | 결과 |
| --- | --- | --- |
| Q-01,02,09 | q01q02q09: 시작, 5개 유일·범위·순서, 혼합 정오답 60점, 새 ID; API 응답 테스트 별도 | 핵심 PASS / HTTP NOT_RUN |
| Q-03 | q03: 1000개 한도 및 30분 만료·재생성; HTTP 503 테스트 별도 | 핵심 PASS / HTTP NOT_RUN |
| Q-04,05,10 | q04q05q10: 20점/0점, 동일 제출 스냅샷, 과거 응답과 다음 처리의 독립 | 핵심 PASS / HTTP·실 FE 동작 NOT_RUN |
| Q-06 | q06: 두 동시 제출, 결과 동일·한 번만 채점 | 핵심 PASS |
| Q-07 | q07: 잘못된 ID·없는 게임·미래 문제, 이후 정상 처리; JSON/HTTP 별도 | 핵심 PASS / HTTP NOT_RUN |
| Q-08 | q08: 마지막 오답 60점·COMPLETED·null 및 중복 | 핵심 PASS / HTTP NOT_RUN |
| Q-11 | q11: 다른 ID 격리, 재전송 수명 미연장, 만료·재시작 | 핵심 PASS / HTTP NOT_RUN |

## 실행 증거
| 단계 | 명령 및 결과 |
| --- | --- |
| 기존 기준 빌드 | ./gradlew --offline --no-daemon test, exit 1: Gradle 8.14.7 다운로드 Network is unreachable. 기존 테스트 실행 전 |
| JDK 컴파일 시도 | javac 직접 실행 exit 127; java -m jdk.compiler/com.sun.tools.javac.Main --release 17 exit 2(릴리스 지원 데이터 없음) |
| 핵심 컴파일 | java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -d /tmp/c04-classes [multiplication의 web 제외 main Java 및 MultiplicationCoreChecks.java], exit 0; JDK 21에서 Java 17 소스/바이트코드 설정, 모듈 경로 경고. 실제 JDK17 API 호환성 완전 검증 아님 |
| 핵심 실행 | java -cp /tmp/c04-classes com.chs.channel.multiplication.MultiplicationCoreChecks, exit 0: 7 그룹 모두 PASS (11 Q의 핵심 기대값, API 계약 전체 검증 아님) |
| Spring 전체 빌드, 신규 JUnit/MockMvc 및 기존 MariaDB 회귀 | BLOCKED: Gradle 배포/의존성 다운로드 불가, Docker 미설치 확인. 실제 Spring/Jackson 직렬화·Bean·HTTP 동작은 검증 못 함 |
| 독립 QA / 발행 | NOT_RUN / 별도 branch에 기록하는 범위 (main 미병합) |

## 잔여 작업
실행 환경에서 프로젝트 Gradle Wrapper 및 의존성, JDK 17 이상, Docker를 확보하고 ./gradlew --no-daemon test 실행. 개발자 API 계약·ProblemDetail 및 실제 앱 기동 확인 필요. 사용자 직접 코드 수정은 관찰되지 않았으나 독립 수용 검토 및 사전 평가 분모 확정이 없어 AI 자동 구현률 미측정. 이 보고서는 동일 대화에서 작성·검증한 결과로 독립적인 모델 평가 아님.

## 시연용 실행 (인터넷망 로컬 PC)
기존 README의 MariaDB 실행 방법과 DB_PASSWORD 환경 변수를 따르고 Gradle Wrapper로 전체 테스트, bootRun을 실행한다. 게임만 메모리이며 기존 서비스 때문에 애플리케이션 전체는 MariaDB를 사용할 수 있다. API 주소는 기존 기본값 127.0.0.1:8080.
```sh
./gradlew --no-daemon test
./gradlew bootRun
# 별도 터미널
curl -i -X POST http://127.0.0.1:8080/api/v1/multiplication/games
# 반환된 gameId 및 현재 문제의 답으로 아래 치환
curl -i -X POST 'http://127.0.0.1:8080/api/v1/multiplication/games/<gameId>/answers' \
  -H 'Content-Type: application/json' --data '{"questionId":1,"answer":21}'
```
게임 시작→답 제출 5회→완료 결과, 중복 제출 원본 결과 반환을 확인한다. 이 명령은 재현 안내이며 현재 실행 환경에서 HTTP 호출은 NOT_RUN. 사용자가 Draft PR/기존 CI 실행을 별도 승인함. CI 상태는 PR의 실제 workflow 기록에서 확인한다.
