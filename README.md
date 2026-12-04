# 빌려쓰다 — 교내 공용 물품 대여·반납 관리

Java 17 이상 / Servlet·JSP / JSTL / JDBC / MySQL 기반의 수업용 웹 프로젝트입니다. Java 21, Maven, 빌드된 클래스와 라이브러리를 프로젝트에 포함했으므로 바탕화면 폴더에서 바로 실행할 수 있습니다.

Git 저장소에는 `.tools/`, `target/`, `data/`, `logs/`가 포함되지 않습니다. 새로 clone한 환경에서는 Java 17 이상과 Maven을 설치하고 아래의 별도 Maven 빌드·실행 명령을 사용하세요. 바탕화면에 복사한 폴더에는 기존 실행 환경이 함께 있습니다.

## 가장 빠른 실행

1. `실행.cmd`를 더블 클릭합니다.
2. 브라우저에서 **http://localhost:8080/app/catalog** 에 접속합니다.
3. 관리자 또는 일반 회원으로 로그인합니다.
4. 종료할 때 실행 창에서 `Ctrl+C`를 누릅니다.

| 데모 역할 | 아이디 | 비밀번호 |
|---|---|---|
| 관리자 | admin | DemoAdmin!2026 |
| 일반 회원 | student | DemoUser!2026 |
| 추가 회원 | student2 / student3 / student4 | DemoUser!2026 |

기본 실행은 **H2 파일 DB의 MySQL 호환 모드**를 사용합니다. 데이터는 `data/borrow.mv.db`에 유지됩니다. 실제 MySQL 연결 방법은 아래에 있습니다. 데모 계정은 학습용 데이터입니다.

## 기능과 사용 흐름

- 회원가입, 로그인·로그아웃, 프로필·비밀번호 변경, 미반납 검증 후 탈퇴(비활성화)
- 분류 등록·수정·삭제, 물품 종류 등록·수정·사용 종료, 실물 등록·상태 변경·오등록 삭제
- 물품 검색·분류 필터, 실물별 대여 가능 상태, 관심 등록·해제
- 관리자 다중 물품 대여 등록, 본인 또는 관리자 전체 대여 조회, 연체 조회
- 실물별 부분 반납, 파손 반납 시 정비 전환, 재대여
- 대여 이력의 미반납·연체 필터와 대여 묶음별 진행 표시(미반납 / 부분 반납 / 전체 반납, 반납 수/전체 수)
- 본인이 반납한 대여 상세의 후기 작성·수정·삭제, 물품 상세의 평균 평점
- 운영 통계: 현재 미반납·연체 수, 기간별 반납·지연 반납·파손 반납 수, 실물 상태 분포, 물품 종류별 대여 수와 평균 평점

관리자: `분류·물품 등록` → 물품 상세에서 `보유 실물 추가` → `새 대여 등록`에서 회원과 실물 선택 → `대여·반납 이력`에서 반납 처리. 한 대여의 모든 실물을 반납하면 전체 반납이 완료됩니다. 반납 화면은 실물별 처리이며, 서버 서비스는 여러 상세를 한 트랜잭션으로 반납하는 것도 지원합니다.

일반 회원: 물품을 둘러보고 실제 대여는 관리자에게 요청합니다. 로그인 후 자신의 이력·관심 물품을 확인하고 반납한 물품에 후기를 작성합니다.

심화 AI 기능은 명세서에서 허용한 **아이디어 문서**로 제공하며 외부 AI API는 연결하지 않았습니다. `docs/AI_기능_아이디어.md`를 참고하세요.

## MySQL 8.4 연결

기존 DB를 변경하지 않도록 새 데이터베이스를 생성한 뒤 사용합니다. MySQL Workbench에서 다음을 실행하세요.

```sql
CREATE DATABASE borrow_campus CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE borrow_campus;
```

1. `sql/schema.sql`을 실행합니다.
2. **빈 테이블에서만** `sql/seed.sql`을 실행합니다. 이 파일은 재실행용 upsert 스크립트가 아닙니다.
3. 해당 DB에 접근할 MySQL 사용자 계정을 준비합니다.
4. `.env.example.ps1`을 `.env.ps1`로 복사하고 DB 사용자·비밀번호를 입력합니다.
5. 서버를 재시작합니다.

`INIT_DB`는 기본적으로 꺼져 있습니다. MySQL 설정 시 수동 생성한 테이블을 사용하며 H2 데모 DB와 데이터가 공유되지 않습니다. 샘플 이력의 기준일은 2026년 10월입니다. 대여일과 반납 예정일은 한국 표준시로 다룹니다.

## 빌드·테스트

```powershell
# 프로젝트에 포함된 실행 환경 사용
.\start.ps1 -Test
.\start.ps1 -Build

# 별도 Java 17+ / Maven 환경에서도 가능
mvn test package dependency:copy-dependencies -DincludeScope=runtime
mvn exec:java
```

`테스트.cmd`로도 테스트를 실행할 수 있습니다. 테스트는 별도 메모리 DB에서 실행됩니다. MySQL 회귀 테스트는 폐기 가능한 격리 서버에서만 아래처럼 실행합니다. 테스트가 생성한 `borrow_test_<무작위 값>` 데이터베이스만 생성·삭제합니다.

```powershell
$env:TEST_MYSQL_SERVER='jdbc:mysql://127.0.0.1:3397/'
$env:INIT_DB='true'
# 이 테스트 옵션은 격리 서버의 암호 없는 root 접속을 가정합니다.
mvn test
Remove-Item Env:TEST_MYSQL_SERVER
Remove-Item Env:INIT_DB
```

WAR 파일은 `target/borrow-campus.war`에 있습니다. 외부 Tomcat 10.1에 배포할 경우 Java 17 이상과 DB 환경 변수를 설정합니다. URL은 `/borrow-campus/app/catalog`입니다. 기본 제공 실행은 내장 Tomcat을 사용하며 `127.0.0.1`에서만 수신합니다. 포트를 바꾸려면 `.env.ps1`에 `$env:PORT='8081'`을 설정하세요.

## 구조

```text
src/main/java/kr/campus/
  Main.java                 내장 Tomcat 실행
  controller/AppServlet.java 요청·세션·CSRF·JSP 연결
  domain/Actor.java          로그인 사용자 정보
  service/CampusService.java 업무 규칙·권한·트랜잭션
  service/Passwords.java     PBKDF2 비밀번호 해시
  repository/Database.java   연결·초기화·트랜잭션
  repository/Repository.java 파라미터 바인딩 JDBC SQL 실행
src/main/resources/         초기 스키마와 샘플 데이터
src/main/webapp/             JSP와 반응형 CSS
src/test/java/               업무 통합 테스트
sql/                        MySQL 실행용 SQL
docs/                       원본 명세서·ERD·검증 결과
.tools/                     프로젝트 전용 Java·Maven·캐시
```

DB 식별자와 컬럼은 명세서와 동일합니다. SQL 수정 시 실행용 `sql/`과 초기화용 `src/main/resources/`의 파일을 함께 반영하세요. `tools/generate_seed.py`는 샘플 SQL을 새 비밀번호 salt로 다시 작성하는 개발용 도구이며 실행에 Python은 필요하지 않습니다.

## 파생 정보 뷰와 조회 SQL

대여 가능 여부·반납 진행은 저장하지 않고 이력에서 계산하며, 반복되는 계산은 `schema.sql`의 뷰로 정의했습니다. 9개 테이블 구조는 명세서와 같습니다.

| 뷰 | 내용 |
|---|---|
| `v_open_rental_items` | 반납 기록이 없는 대여 상세 (미반납 판단의 단일 기준) |
| `v_unit_availability` | 실물별 현재 상태: AVAILABLE / RENTED / MAINTENANCE / RETIRED / INACTIVE |
| `v_rental_status` | 대여 묶음별 전체·반납 수와 OPEN / PARTIAL / RETURNED |

연체는 현재 시각에 따라 달라지므로 뷰에 넣지 않고, 애플리케이션이 한국 표준시 기준 시각을 바인딩해 비교합니다. DB 서버의 시간대가 UTC여도 연체 판정이 어긋나지 않습니다. 잠금이 필요한 대여·반납 검사는 뷰가 아닌 원본 테이블에 `FOR UPDATE`를 사용합니다.

`sql/queries.sql`에는 현황·통계 조회, **무결성 점검 쿼리**(실물당 미반납 2건 이상, 상세 없는 대여, 대여보다 이른 반납 등: 결과 0행이 정상), 인덱스 확인용 `EXPLAIN`이 있습니다. 테스트가 이 파일 전체를 실행하고 무결성 점검 결과가 비어 있는지 확인합니다.

기존 DB에 적용할 때: 뷰는 `CREATE OR REPLACE VIEW`라 `schema.sql`을 다시 실행하면 생성됩니다. 통계용 인덱스는 새 테이블에만 만들어지므로 기존 MySQL DB에서는 `CREATE INDEX idx_returns_time ON return_records(returned_at);`를 한 번 실행하세요. 샘플 데이터의 대여 9번은 초기화 시각 기준 "진행 중(연체 아님)" 사례입니다.

## 무결성·권한

대여·반납은 동일 Connection에서 커밋하거나 전체 롤백합니다. 회원 → 물품 종류 ID → 실물 ID 순서로 잠그고 미반납 여부를 다시 검사합니다. DB의 UNIQUE 제약이 중복 아이디·관리번호·반납·후기를 추가로 차단합니다. 수량, 연체, 대여 가능 상태는 이력에서 계산합니다.

중복 아이디·분류명·관리번호, 물품이 등록된 분류 삭제, 사용 종료 물품의 관심 등록은 SQL 오류 전에 서비스에서 확인해 구체적인 안내 문구를 보여 줍니다. 서버에서 관리자·본인 권한을 검증합니다. 일반 회원가입은 USER만 생성합니다. 관리자 계정의 일반 탈퇴는 제한합니다. 비밀번호는 PBKDF2-HMAC-SHA256(210,000회, 무작위 salt)로 저장하며, 변경 시 현재 비밀번호를 확인합니다. POST에 CSRF 토큰을 사용하고 JSP 출력은 이스케이프합니다.

## 참고 문서

- `docs/빌려쓰다_DB_프로젝트_명세서.pdf`
- `docs/빌려쓰다_DB_프로젝트_명세서.md`
- `docs/빌려쓰다_ERD.mmd`
- `docs/검증결과.md`

Tomcat의 런타임 요구사항: https://tomcat.apache.org/migration-10.1.html
Maven 배포 정보: https://maven.apache.org/docs/3.9.11/release-notes.html
