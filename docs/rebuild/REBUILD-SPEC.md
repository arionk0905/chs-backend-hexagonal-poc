# 연구개발망 채널 백엔드 재구축 설계서

**전달 순서: 2/2 (LLM-BUILD-PROMPT.md 전달 이후 이 문서 전체를 두 번째 메시지로 전달)**

이 문서 마지막의 STEP 0 실행 지시까지 함께 전달한다. 별도 지시문을 추가하지 않아도 된다. 앞선 구현 지침의 승인 게이트를 준수하며 STEP 0 승인 전에는 개발에 착수하지 않는다.

- 기준 저장소: chs-backend-hexagonal-poc
- 기준 main commit: ee1eccf805c226f2cd10144db69cd97ccad3b45c
- 작성일: 2026-12-11
- 목적: 외부 GitHub를 clone하지 않고, 승인된 이 설계 문서만으로 연구개발망 내 GitLab에 기능적으로 동등한 Spring Boot PoC를 독립 구현한다.
- 상태: 원본 소스 정적 대조 기반. 신규 환경에서 빌드·실행 검증은 아직 하지 않았다.
- 범위: 원본 main의 상품 조회, 요청 접수/조회, MariaDB, 데모/HTTP 계정계 어댑터. 실제 금융 거래, 인증, 운영 배포, 실제 MCI/EAI 전문은 범위 외.
- 원본 PR #2(MCI/EAI/EIMS 문서), #4(MCI 어댑터), #5(담보대출 인터뷰)는 미병합 상태이므로 원본 main 재현 범위에서 제외한다. 본 문서의 환경 점검, 추가 테스트 및 GitLab 절차는 재구축을 위한 신규 권고 사항이다.

## 1. 목표와 기술 기준

단일 Gradle 프로젝트, 단일 Spring Boot WAS에서 업무 기능별로 패키지를 나눈다. Hexagonal Architecture(Ports & Adapters)를 적용해 업무 로직과 저장·통신 기술을 분리한다. 멀티모듈 Gradle이나 MSA, 이벤트 버스, ORM은 도입하지 않는다. 향후 개발 PRD 기반 코드 자동 생성의 참조 구조가 되도록 하되 이번 단계에서는 두 샘플 업무만 재현한다.

| 항목 | 원본 선언값 |
|---|---|
| Java | 소스/컴파일 release 17, JDK 17 이상 |
| Spring Boot | 4.1.2 |
| Gradle Wrapper | 8.14.7 |
| DB | MariaDB 11.8 |
| DB 접근 | Spring JdbcClient, MariaDB JDBC driver |
| HTTP | Spring Web MVC, RestClient, JDK HttpClient |
| 테스트 | JUnit 5, MockMvc, Testcontainers MariaDB, JDK HttpServer |
| 패키지 | com.chs.channel |
| 프로젝트명 | chs-backend-hexagonal-poc |
| 버전 | 0.1.0-SNAPSHOT |

위 버전은 원본의 선언값이며 연구개발망에서의 확보 가능성·호환성이 확인된 값은 아니다. 변경이 필요하면 이유, 대체 버전, API/import 차이, 검증 계획을 기록하고 담당자 승인 후 적용한다.

## 2. 아키텍처

```mermaid
flowchart TD
    FE["채널 FE / API Client"] --> WEB["REST Controller"]
    WEB --> IN["Input Port"]
    IN --> APP["Application Service"]
    APP --> DOMAIN["Domain"]
    APP --> OUT["Output Port"]
    OUT --> DBAD["MariaDbChannelRequestAdapter"]
    OUT --> DEMO["DemoCoreProductAdapter"]
    OUT --> HTTP["CoreProductHttpAdapter"]
    DBAD --> DB["MariaDB"]
    HTTP --> STUB["계정계 HTTP Stub"]
    EIMS["EIMS 샘플 계약 JSON"] -. 개발 시 참조 .-> HTTP
```

- Domain: 순수 Java record, enum, 값 검증. Spring/JDBC/HTTP/JSON DTO에 의존하지 않는다.
- Application: 입력 포트 구현, 업무 처리, 출력 포트 호출. 프레임워크 및 구체 어댑터에 의존하지 않는다.
- Inbound Adapter: 채널 JSON DTO, HTTP 상태코드, 입력값·도메인 오류 매핑.
- Outbound Adapter: SQL 및 DB row 매핑 또는 전문 생성, 통신, 외부 응답 검증. 외부 DTO를 도메인 모델로 변환한다.
- Configuration: Spring Bean 조립 지점. 생성자 주입. 기본 프로필은 Demo, core-http 프로필은 HTTP 구현을 선택한다.
- 의존 방향은 adapter → application/port → domain. Application이 adapter를 직접 생성/호출하지 않는다.
- EIMS는 현 단계에서 개발 시 참조하는 합성 계약 JSON이며 런타임 서버가 아니다.
- 추후 실제 MCI는 CoreProductLookup의 새 구현으로 교체할 수 있다. 실제 MCI/EAI 계약 및 인증·라우팅 정책은 내부 담당자 확인 이후 별도 설계한다.

## 3. 디렉터리 및 클래스 목록

```text
chs-backend-hexagonal-poc/
  README.md
  build.gradle
  settings.gradle
  compose.yaml
  gradlew / gradlew.bat
  gradle/wrapper/
  docs/eims/CHS-CORE-001-v1.0.json
  src/main/java/com/chs/channel/
    ChannelBackendApplication.java
    config/ChannelConfiguration.java
    product/
      domain/Product.java
      domain/ProductCode.java
      application/ProductInquiryService.java
      application/port/in/ProductInquiry.java
      application/port/out/CoreProductLookup.java
      application/port/out/CoreLookupFailure.java
      adapter/in/web/ProductInquiryController.java
      adapter/out/core/DemoCoreProductAdapter.java
      adapter/out/core/http/CoreProductHttpAdapter.java
    request/
      domain/ChannelRequest.java
      application/ChannelRequestService.java
      application/port/in/ChannelRequests.java
      application/port/out/ChannelRequestStore.java
      adapter/in/web/ChannelRequestController.java
      adapter/out/mariadb/MariaDbChannelRequestAdapter.java
  src/main/resources/
    application.yml
    db/mariadb/schema.sql
  src/test/java/com/chs/channel/
    ChannelApiTest.java
    CoreHttpProfileTest.java
    MariaDbTestConfiguration.java
```

원본의 업무 인터뷰 문서 및 GitHub Actions는 애플리케이션 재현에 필요하지 않다. GitLab CI는 내부 Runner/빌드 환경이 확보된 이후 별도 구성한다. Gradle Wrapper JAR/스크립트는 LLM이 바이너리를 추측 생성하지 말고 승인된 Gradle 배포본의 wrapper 태스크로 생성한다.

## 4. 빌드와 환경 설정

원본 build.gradle:

```groovy
plugins {
    id 'java'
    id 'org.springframework.boot' version '4.1.2'
}
group = 'com.chs'
version = '0.1.0-SNAPSHOT'
repositories { mavenCentral() }
dependencies {
    implementation platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES)
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'
    implementation 'org.springframework.boot:spring-boot-starter-restclient'
    implementation 'org.springframework.boot:spring-boot-starter-jdbc'
    runtimeOnly 'org.mariadb.jdbc:mariadb-java-client'
    testImplementation 'org.springframework.boot:spring-boot-starter-webmvc-test'
    testImplementation 'org.springframework.boot:spring-boot-testcontainers'
    testImplementation 'org.testcontainers:testcontainers-mariadb'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
tasks.withType(JavaCompile).configureEach {
    options.release = 17
    options.encoding = 'UTF-8'
}
tasks.named('test') { useJUnitPlatform() }
```

settings.gradle: rootProject.name = 'chs-backend-hexagonal-poc'

원본 application.yml:

```yaml
spring:
  application:
    name: chs-backend-hexagonal-poc
  datasource:
    url: "${DB_URL:jdbc:mariadb://127.0.0.1:${DB_PORT:3306}/${DB_NAME:chs_poc}}"
    username: "${DB_USERNAME:chs}"
    password: "${DB_PASSWORD:}"
  sql:
    init:
      mode: never
  mvc:
    problemdetails:
      enabled: true
server:
  address: ${SERVER_ADDRESS:127.0.0.1}
  port: ${SERVER_PORT:8080}
core:
  http:
    base-url: ${CORE_BASE_URL:http://127.0.0.1:8091}
    connect-timeout-ms: ${CORE_CONNECT_TIMEOUT_MS:1000}
    read-timeout-ms: ${CORE_READ_TIMEOUT_MS:2000}
```

### 연구개발망 사전 점검 (신규)

1. java -version, javac -version, gradle -v 또는 승인된 wrapper, git --version을 확인한다. Docker 사용 가능 여부, 내부 Maven/Gradle plugin 저장소, DB 서버 및 내부 컨테이너 레지스트리 접근 여부도 확인한다.
2. Maven Central / Gradle Plugin Portal / Gradle 배포 URL에 접근 불가하면 승인된 내부 미러 또는 사전 확보된 의존성 캐시를 사용한다. settings.gradle의 pluginManagement 및 build.gradle의 repositories, wrapper distributionUrl을 내부 승인 주소로 조정한다. 존재하지 않는 URL을 만들어내지 않는다. 내부 저장소 인증 정보는 환경변수 등 승인된 비밀 관리 방식으로 전달한다.
3. Gradle 오프라인 모드는 필요한 의존성이 모두 확보된 뒤 사용한다. 원본 wrapper의 SHA256은 903bfc4bc7622323124054c10f509246212a1902948bdaf26c379cca8735e856이며 동일 배포본에 한해 사용한다. 대체 배포본은 승인된 체크섬을 확인한다.
4. Docker가 가능하면 승인된 MariaDB 11.8 이미지로 compose를 실행한다. 불가능하면 승인된 연구개발망 MariaDB의 PoC 전용 DB/계정을 사용한다. 실제 은행 운영 DB는 사용하지 않는다.
5. 서버 기본 바인딩은 localhost. 연구개발망 내 다른 개발 PC 접속이 필요하면 내부 보안정책에 따라 바인딩 및 방화벽을 별도 승인받는다. 자격증명·실제 고객정보를 소스/문서/로그에 포함하지 않는다. 망분리 정책을 우회하지 않는다.

## 5. 기능 A: 요청 접수/조회

### 도메인 및 포트

- ChannelRequest record(UUID id, String subject, Status status, Instant createdAt). Status enum은 RECEIVED만 존재한다.
- id/status/createdAt은 null 불가. subject가 null, isBlank(), 원문 길이 120 초과이면 InvalidSubject(IllegalArgumentException)를 발생시킨다. 길이는 strip 이전에 검사하며 저장값은 strip 처리한다.
- ChannelRequests: ChannelRequest receive(String subject); Optional<ChannelRequest> find(UUID id).
- ChannelRequestStore: void insert(ChannelRequest request); Optional<ChannelRequest> find(UUID id).
- ChannelRequestService: 생성자로 store와 Clock을 받는다. receive에서 UUID.randomUUID(), RECEIVED, clock.instant()로 생성하고 insert 성공 이후 반환. find는 store.find에 위임한다.
- ChannelConfiguration: Clock.tick(Clock.systemUTC(), Duration.ofNanos(1000))으로 마이크로초 정밀도를 맞춘다.
- RECEIVED는 PoC DB에 접수 기록이 저장됐음을 의미한다. 실제 상품 신청이나 계정계 거래 성공이 아니다. 업무 상태관리·재시도·중복방지 정책을 임의 추가하지 않는다.

### 채널 REST API

| Method | Path | 입력 | 정상 응답 |
|---|---|---|---|
| POST | /api/v1/channel-requests | {"subject":"채널 POC 요청"} | 201 Created + Location |
| GET | /api/v1/channel-requests/{id} | UUID path variable | 200 OK |

```json
{"id":"c81a448e-0b3b-4a9b-85c4-597f9d9ff1de","subject":"채널 POC 요청","status":"RECEIVED","createdAt":"2026-12-11T01:00:00.123456Z"}
```

Location: /api/v1/channel-requests/{id}. 예시 UUID와 시간은 설명용이며 실제 생성한다.
잘못된 제목/UUID는 400, 존재하지 않는 UUID는 404. Spring ProblemDetail을 사용한다. DB 저장 실패를 201로 위장하지 않는다. 원본에 별도의 DB 오류 정책은 없으므로 신규 정책을 도입할 경우 구분 기록한다.

### MariaDB DDL 및 접근

```sql
CREATE TABLE IF NOT EXISTS channel_request (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    subject VARCHAR(120) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

JdbcClient의 이름 기반 파라미터를 사용한다. insert: INSERT INTO channel_request (id, subject, status, created_at) VALUES (:id,:subject,:status,:createdAt). find: SELECT id, subject, status, created_at FROM channel_request WHERE id=:id. UUID는 문자열로, status는 enum.name(), Instant는 UTC LocalDateTime으로 저장하며 읽을 때 UTC Instant로 복원한다. 데이터 생성 및 조회 시 createdAt이 동일해야 한다. JPA/ORM을 사용하지 않는다.

원본 Compose는 mariadb:11.8, MARIADB_RANDOM_ROOT_PASSWORD=1, MARIADB_ROOT_HOST=localhost, MARIADB_DATABASE=DB_NAME 기본 chs_poc, MARIADB_USER=DB_USERNAME 기본 chs, MARIADB_PASSWORD=필수 DB_PASSWORD를 사용한다. 127.0.0.1:${DB_PORT:-3306}:3306으로 포트를 매핑한다. mariadb-data 볼륨과 schema.sql의 /docker-entrypoint-initdb.d/01-channel-request.sql 읽기 전용 마운트, healthcheck.sh --connect --innodb_initialized 헬스체크를 구성한다. 초기화 DDL은 새 볼륨에 적용되므로 기존 DB에는 사전 적용한다. 데이터를 임의 삭제하지 않는다.

## 6. 기능 B: 상품 조회

### 도메인 및 포트

- ProductCode record(String value): 정규식 [A-Z0-9_-]{1,20}만 허용. null 포함 위반 시 IllegalArgumentException. 자동 대문자 변환/trim 없음.
- Product record(ProductCode code, String name): 코드·이름 null 불가, 이름 isBlank 불가.
- ProductInquiry: Optional<Product> inquire(ProductCode code).
- CoreProductLookup: Optional<Product> find(ProductCode code). 상품 없음만 Optional.empty(); 통신/계약 오류는 CoreLookupFailure.
- CoreLookupFailure extends RuntimeException. Kind: UNAVAILABLE, INVALID_RESPONSE, TIMEOUT; 생성자 (Kind kind, Throwable cause), kind() 제공.
- ProductInquiryService: CoreProductLookup 생성자 주입, inquire는 core.find에 위임.
- DemoCoreProductAdapter: SAMPLE-DEPOSIT만 Product(code, "POC 예금 상품") 반환. 나머지 valid code는 empty.

### 채널 REST API

POST /api/v1/core/product-inquiries, Content-Type: application/json

요청: {"productCode":"SAMPLE-DEPOSIT"}
응답 200: {"productCode":"SAMPLE-DEPOSIT","productName":"POC 예금 상품"}

채널 응답에는 계정계 header, resultCode, 전문 원문을 노출하지 않는다.

| 조건 | 채널 HTTP 상태 |
|---|---|
| 유효한 상품 조회 성공 | 200 |
| null/형식 위반 코드 | 400 |
| 상품 없음 | 404 |
| UNAVAILABLE / INVALID_RESPONSE | 502 |
| TIMEOUT | 504 |

Controller에서 ProductCode를 생성하고 오류를 400으로 매핑한다. Optional.empty는 404. CoreLookupFailure는 ExceptionHandler에서 ProblemDetail로 변환한다.

## 7. 계정계 HTTP Adapter 및 EIMS 샘플

원본은 core-http 프로필에서만 CoreProductHttpAdapter를 선택한다. 기본 프로필과 채널 API 계약은 동일하다. 실제 MCI는 구현하지 않는다.

- RestClient.Builder에 CORE_BASE_URL, JdkClientHttpRequestFactory(HttpClient)를 설정한다. 연결 1000ms/읽기 2000ms 기본값, 환경변수로 변경.
- POST /core/v1/product-inquiries, Content-Type 및 Accept application/json.
- 요청마다 새 UUID requestId 생성. messageId=CHS-CORE-001, version=1.0.
- HTTP 응답은 정확히 200이어야 한다. body null 또는 header(세 필드 전체) 불일치는 INVALID_RESPONSE.
- resultCode=1001이면 empty. 0000 이외의 코드, 0000인데 body 없음, 요청 상품 코드와 응답 상품 코드 불일치, 상품명 null/blank이면 INVALID_RESPONSE.
- ResourceAccessException의 가장 구체적 원인이 HttpTimeoutException 또는 SocketTimeoutException이면 TIMEOUT, 그 외 UNAVAILABLE. 다른 RestClientException 및 HTTP 비정상 상태/응답 파싱 오류는 INVALID_RESPONSE.
- 외부 오류를 임의 성공/상품 없음으로 치환하지 않는다. 자동 재시도 없음.
- 외부 계약 DTO는 HTTP 어댑터 내부 record로 둔다: Header(String messageId,String version,UUID requestId), RequestBody(String productCode), CoreRequest(Header header,RequestBody body), ResponseBody(String productCode,String productName), CoreResponse(Header header,String resultCode,ResponseBody body).

docs/eims/CHS-CORE-001-v1.0.json으로 아래 합성 계약을 생성한다. 실제 내부 EIMS/MCI 코드가 아니다.

```json
{
  "messageId":"CHS-CORE-001",
  "version":"1.0",
  "status":"POC_SAMPLE",
  "name":"상품 기본정보 조회",
  "transport":{"method":"POST","path":"/core/v1/product-inquiries","contentType":"application/json","httpStatus":200},
  "request":{"header":{"messageId":"CHS-CORE-001","version":"1.0","requestId":"c81a448e-0b3b-4a9b-85c4-597f9d9ff1de"},"body":{"productCode":"SAMPLE-DEPOSIT"}},
  "successResponse":{"header":{"messageId":"CHS-CORE-001","version":"1.0","requestId":"c81a448e-0b3b-4a9b-85c4-597f9d9ff1de"},"resultCode":"0000","body":{"productCode":"SAMPLE-DEPOSIT","productName":"POC 예금 상품"}},
  "missingProductResponse":{"header":{"messageId":"CHS-CORE-001","version":"1.0","requestId":"c81a448e-0b3b-4a9b-85c4-597f9d9ff1de"},"resultCode":"1001"}
}
```

## 8. 테스트 및 인수 기준

원본 테스트는 총 5개 테스트 메서드를 정의한다. 실행 결과를 이번 문서 작성 과정에서 재검증한 것은 아니다.

| 구분 | 원본 테스트/검증 |
|---|---|
| ChannelApiTest | POST 저장 후 GET, subject strip/상태/createdAt 일치 |
| ChannelApiTest | 공백 제목 400, invalid UUID 400, 미존재 UUID 404 |
| ChannelApiTest | 기본 Demo 상품 200, 없는 상품 404, invalid code 400, header 미노출 |
| CoreHttpProfileTest | core-http 활성화, 로컬 JDK HttpServer 임의 포트, 전문 messageId/version/requestId/productCode 검증, 정상 변환 |
| CoreHttpProfileTest | 응답 header 불일치 시 502 |

MariaDbTestConfiguration은 TestConfiguration + ServiceConnection, MariaDBContainer("mariadb:11.8").withInitScript("db/mariadb/schema.sql")로 테스트용 독립 DB를 제공한다. 원본 HTTP 테스트는 DynamicPropertySource로 stub 주소를 주입한다. Spring Boot 4 원본 테스트 import는 org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc 및 tools.jackson.databind.json.JsonMapper를 사용한다. 승인된 다른 버전이면 그 버전에 맞는 API를 확인한다.

추가 인수 테스트(신규 권고): subject null/121자, 상품 코드 경계/null, DB 오류 시 성공 미반환, HTTP 1001/비정상 status/잘못된 JSON/응답 코드/상품명 불일치, 연결 실패 502, 타임아웃 504, Domain/Application 의존성 검토. 미실행 테스트는 NOT_RUN으로 보고한다.

Docker 금지 환경에서는 승인된 별도 테스트 DB와 격리된 스키마를 쓰는 통합 테스트 방식으로 변경 가능하다. 운영/공용 DB 대상의 데이터 삭제 금지. 단위 테스트와 통합 테스트 결과는 분리한다. Docker/Testcontainers를 실행하지 못했다면 해당 테스트를 PASS로 표시하지 않는다.

## 9. 실행 및 GitLab 인계 (신규 권고)

1. 빈 로컬 프로젝트를 만들고 환경·의존성 확인 결과를 기록한다.
2. build/settings/Wrapper 및 Domain/Port/Application 구현 → 순수 Java 단위 검증 → Adapter/Configuration/DDL → API 통합 테스트 순서로 작업한다.
3. 승인된 Docker 환경이면 DB_PASSWORD를 환경변수로 설정하고 docker compose up -d --wait. 외부 DB 방식이면 DB_URL/DB_USERNAME/DB_PASSWORD 지정 후 DDL 적용. ./gradlew test, ./gradlew bootRun 실행(Windows는 gradlew.bat).
4. curl 또는 PowerShell Invoke-RestMethod로 아래 API를 호출하고 상태/응답/DB 저장을 확인한다. Windows에서는 curl.exe 또는 Invoke-RestMethod를 명시한다.
```sh
curl -i http://127.0.0.1:8080/api/v1/channel-requests -H 'Content-Type: application/json' --data '{"subject":"채널 POC 요청"}'
curl -i http://127.0.0.1:8080/api/v1/core/product-inquiries -H 'Content-Type: application/json' --data '{"productCode":"SAMPLE-DEPOSIT"}'
```
GET은 POST의 Location을 사용한다. core-http는 테스트 stub을 기동한 뒤 SPRING_PROFILES_ACTIVE=core-http와 CORE_BASE_URL 지정.
5. .gitignore에 .gradle/, build/, IDE 산출물, .env, 로컬 인증 정보 등을 제외한다. 실제 내부 GitLab URL 및 권한이 확인되기 전 임의 push하지 않는다. 승인된 새 GitLab 프로젝트에 담당자 확인 후 초기 커밋 및 push한다. 기존 저장소라면 기존 이력을 보존하고 feature branch/MR로 진행한다.
6. README에 내부 실행법, 환경변수, API, 미결 사항을 남기고 테스트 보고서를 작성한다. 산출물은 재현 설계서, 소스, 테스트, EIMS 합성 계약, DB DDL, 환경 설정, 실행 증적이다.

### 완료 조건

- 승인된 내부 의존성으로 빌드 가능.
- 기본 프로필 상품 조회, 요청 접수/조회 DB 연동 검증.
- HTTP 프로필에서 채널 API 변경 없이 합성 계정계 전문 송수신 및 오류 매핑 검증.
- 도메인/애플리케이션 계층이 어댑터 또는 Spring에 의존하지 않음.
- 테스트 결과 및 환경 차이 기록, GitLab 등록은 담당자 승인·권한 범위에서 완료.
- 원본 소스와 바이트 동일한 복제가 아닌, 명세 기준 기능·구조 동등성 재구축이다.

## 10. 이후 확장 범위 (이번 구현 제외)

- 실제 MCI/EAI/EIMS 계약, Oracle/기존 DB 연결, 통합 인증, 운영 보안·트랜잭션 정책은 내부에서 확정한다.
- 실제 업무별 PRD를 입력받아 코드·테스트를 생성하는 Skill/Agent는 이 기준 PoC 검증 이후 별도 추진한다.
- 코드 자동 생성률 80%는 후속 TF 평가 목표이며 본 PoC 구현만으로 달성했다고 주장하지 않는다.

## 11. 두 번째 메시지 종료 지시 — STEP 0 환경 조사 및 승인 요청

이상으로 상세 설계서 전달을 완료한다.

앞서 전달한 구현 지침과 이번 상세 설계서를 기반으로 프로젝트를 재구축한다. 단, 아직 소스 개발은 시작하지 않는다.

우선 다음 항목을 정리하라.

1. 프로젝트 목적 및 아키텍처 이해 내용
2. 전체 패키지 및 클래스 구성
3. 필요한 개발환경 및 의존성
4. 연구개발망 환경 확인 명령어 및 확인 결과(확인 가능한 경우)
5. 단계별 구현 계획
6. 설계상 미확정 사항 및 예상 제약사항

환경 확인은 읽기 전용으로 수행하고, 도구가 없다면 사용자에게 실행 명령을 제시하라. 실제 확인된 값과 미확인 값을 구분하라. 이미 제공된 환경 정보는 재사용하라.

STEP 0 환경 조사 결과를 보고한 이후 담당자의 명시적 승인을 기다려라. 보고만으로 STEP 1 착수가 승인된 것으로 간주하지 않는다. 승인 전에는 소스 생성, 파일 변경, 의존성 설치, DB 변경 및 GitLab 등록을 하지 않는다.
