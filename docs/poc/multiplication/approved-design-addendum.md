# B-12 / C-04 구구단 설계 승인 보완 v0.2
2026-12-23 KST · 합성 인터넷망 로컬 PoC · SIM_ONLY (운영 적용 아님)

기준 설계: [B-12 v0.1](https://github.com/arionk0905/ai-native-channel-skills/tree/3efdbabaf219ca8086c2223723d82e59b4a75c8f/evals/technical-design-v2/results/20261222-b12-multiplication)
개발 Skill: [v0.1](https://github.com/arionk0905/ai-native-channel-skills/tree/94ce3d92ce276183bb5632c8eec5e139eaece027/.agents/skills/channel-be-develop)
대상: 기존 chs-backend-hexagonal-poc GitHub main ee1eccf805c226f2cd10144db69cd97ccad3b45c. 35개 원본 blob SHA 일치 확인. 내부 GitLab 접근/판본 검수는 범위 밖.
승인 근거: 대화 2026-12-23, 사용자 "모두 승인하고 진행" (승인 질문의 TD-03~05, 오류 확장, 별도 브랜치, 인터넷망 로컬 테스트 범위). 기술 구현·로컬 검증 및 테스트 브랜치 기록 허용; main 병합·운영 연동·배포 불허.

| 결정 | 확정 범위 |
| --- | --- |
| TD-03 | 2~9 × 1~9 순서쌍 72개 중 5개 비복원 무작위 추출 |
| TD-04 | 최초 유효 답안 결과 보존, 이후 동일 questionId는 최초 스냅샷 반환, 잘못된 형식은 미채점 |
| TD-05 | 단일 JVM, 30분 비활성 만료·최대 1000게임, 1분 정리, 중복은 수명 연장 안 함; 게임 ID 보호·로컬 한정 |
| TD-06 | 기존 ProblemDetail 응답 형식에 errorCode 확장. HTTP 상태 및 코드 의미는 기존 설계 유지. 게임 Controller 내부 처리만, 기존 API 변경 없음. |

U-01 및 의존 U-02를 인터넷망 PoC 합성 범위에서만 SIM_ONLY로 구현 승인. 실제 FE 소비자/운영 계약 검증은 범위 밖; 클라이언트 모의 계약으로만 취급. TI-01/02는 원본 운영/내부 범위를 닫지 않으며 이번 합성 판본에서 승인 범위를 해소한다. 원본 v0.1 및 R-01~06, Q-01~11 유지. TS-G1~G7는 합성 문서·대상·권한의 작성자 대조로만 적용하고 실제 QA와 구분한다. Gradle/HTTP 빌드 미완료 시 전체 성공 주장 금지.

## 평가 분모 (구현 대상)
R 6개, Q 11개. 작업 단위 제안(사람 수용 전 자동화율 산정 금지): U-01 생성 및 문제 추출, U-02 제출/채점/진행, 공통 메모리 상태/경합/만료, API·오류/구성, 테스트. 실제 구현과 함께 작성되어 사전 독립 평가 분모로 확정된 것은 아님. C-05에서 별도 평가 기준으로 확인.
