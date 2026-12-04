# 빌려쓰다 - 교내 공용 물품 대여·반납 관리 서비스

프로젝트 명세서 · ERD 설계안 · Java Track


## 1. 프로젝트 개요

학생이 카메라, 삼각대, 노트북 등 공용 물품을 조회하고 대여·반납 이력을 관리하는 웹 서비스다. 관리자는 물품 종류와 개별 보유 물품을 등록하고, 대여 가능 여부와 연체 현황을 확인한다.

예를 들어 “소니 A6400”은 물품 종류 1개이며, 관리번호 CAM-001과 CAM-002는 서로 다른 실제 보유 물품 2개다. 회원은 카메라 1대와 삼각대 1대를 한 번에 빌린 뒤, 삼각대만 먼저 반납할 수 있다.


## 1.1 학습 목표

- 요구사항에서 개체, 속성, 관계를 도출하고 PK·FK·UNIQUE를 정의한다.
- 물품 종류와 실물, 대여와 대여 상세를 분리하여 중복을 줄인다.
- 부분 반납과 동시 대여 요청을 고려한 데이터 무결성을 설계한다.
- ERD, 테이블 정의서, DDL, 더미 데이터와 JDBC 구현을 연결한다.


## 1.2 범위와 개발 환경

| 구분 | 내용 |
| --- | --- |
| 필수 범위 | 회원, 분류, 물품 종류, 개별 물품, 대여, 대여 상세, 반납: 7개 테이블 |
| 추가 범위 | 관심 물품, 대여 후기: 2개 테이블 / 전체 구현 시 총 9개 |
| 심화 범위 | AI 물품 추천 또는 대여 현황 요약 중 하나 |
| 개발 환경 | Java 17 이상, Servlet/JSP, JDBC, MySQL, Tomcat, MySQL Workbench |
| 사용 데이터 | 팀이 작성한 물품 CSV와 가상 회원·대여·반납 데이터 |
| 범위 경계 | 무료 대여이며 예약, 결제, 벌금, 수리 이력은 이번 설계에서 제외 |

작성 기준: 제공된 DB 과제의 학습 목표와 문서 구성을 참고하여 새 주제로 재구성했다. 이 문서는 설계안이며, DDL 및 애플리케이션 구현은 별도 산출물이다.


# 2. 기능적 요구사항

필수 기능은 7개 핵심 테이블로 구현한다. 실제 물품 인도 및 반납 확인은 관리자 화면에서 처리한다.

| 번호 | 분류 | 요구사항명 | 요구사항 상세 | 수준 |
| --- | --- | --- | --- | --- |
| F501 | 회원 | 가입 | 아이디, 비밀번호, 이름으로 가입한다. 일반 가입의 권한은 USER다. | 필수 |
| F502 | 회원 | 조회·수정 | 본인 정보만 조회·수정한다. 비밀번호는 해시로 저장한다. | 필수 |
| F503 | 회원 | 탈퇴 | 미반납 물품이 없으면 계정을 비활성화한다. | 필수 |
| F504 | 인증 | 로그인·아웃 | 세션을 생성·종료하고 USER/ADMIN 권한을 구분한다. | 필수 |
| F505 | 분류 | 분류 관리 | 관리자가 분류를 등록·조회·수정·삭제한다. 사용 중인 분류는 삭제하지 않는다. | 필수 |
| F506 | 물품 | 종류 관리 | 관리자가 물품명, 분류, 설명을 등록·수정하고 사용 종료한다. | 필수 |
| F507 | 물품 | 목록·상세 | 물품명·분류로 검색하고, 상세에서 대여 가능한 실물 수를 확인한다. | 필수 |
| F508 | 실물 | 보유 물품 관리 | 관리번호가 다른 실물을 등록한다. 정비·폐기 상태를 관리한다. | 필수 |
| F509 | 대여 | 대여 등록 | 관리자가 활성 회원과 1개 이상의 실물을 선택해 대여를 등록한다. | 필수 |
| F510 | 대여 | 이력 조회 | 회원은 본인 이력과 반납 예정일을, 관리자는 전체 이력을 조회한다. | 필수 |
| F511 | 반납 | 부분·전체 반납 | 선택한 대여 상세마다 반납을 1회 기록한다. 반납 시 상태를 점검한다. | 필수 |
| F512 | 현황 | 가능·연체 조회 | 현재 대여 가능 실물과 미반납 연체 항목을 조회한다. | 필수 |
| F513 | 관심 | 관심 물품 | 회원이 물품 종류별로 관심 등록·취소 및 목록 조회를 한다. | 추가 |
| F514 | 후기 | 후기 관리 | 반납 완료한 대여 상세에 후기 1개를 작성·조회·수정·삭제한다. | 추가 |
| F515 | 통계 | 운영 통계 | 물품 종류별 대여 횟수와 기간별 반납·연체 건수를 조회한다. | 추가 |
| F516 | AI | 물품 추천 | 사용 목적을 입력받아 등록된 활성 물품 중 후보를 제안한다. | 심화 |
| F517 | AI | 현황 요약 | 개인 식별정보 없이 집계된 대여·반납 현황을 요약한다. | 심화 |

F516과 F517은 택1 구현 또는 아이디어 문서로 작성한다. AI 응답 자체는 별도 테이블에 저장하지 않으며, 추천 결과는 대여 가능 여부를 다시 검증한다.


# 3. 업무 규칙과 테이블 도출


## 3.1 필수 업무 규칙

- 대여는 관리자가 실제 인도 시 등록한다. 예약·승인 대기 상태는 두지 않는다. 대여 1건에는 대여 상세가 반드시 1개 이상 존재한다.
- 한 실물은 동시에 1건의 미반납 대여에만 포함될 수 있다. 과거에 반납한 뒤 다시 빌리는 것은 허용한다.
- 대여 시각 < 반납 예정 시각이어야 하며, 실제 반납 시각은 대여 시각 이상이어야 한다. 모든 시각은 한국 표준시 기준으로 처리한다.
- 미반납 여부는 return_records의 존재 여부로 판단한다. 연체는 미반납이며 현재 시각이 반납 예정 시각을 지난 경우다.
- 실물의 관리 상태는 ACTIVE, MAINTENANCE, RETIRED다. 대여 가능은 “실물 ACTIVE + 물품 종류 활성 + 미반납 이력 없음”으로 계산한다.
- 대여 중인 실물은 정비·폐기로 변경할 수 없다. 반납 시 점검 결과 DAMAGED이면 같은 트랜잭션에서 MAINTENANCE로 변경한다.
- 대여·반납 이력은 생성 후 수정·삭제하지 않는다. 회원 탈퇴는 비활성화, 물품 삭제는 사용 종료로 처리하여 이력을 보존한다.
- 일반 회원은 자신의 대여·관심·후기만 처리한다. 관리자 권한은 일반 회원가입이나 프로필 수정으로 부여할 수 없다.


## 3.2 이 프로젝트에 필요한 테이블

| 개체 / 테이블 | 분리하는 이유 |
| --- | --- |
| 회원 / members | 대여자, 로그인 정보, 권한과 계정 상태를 관리한다. |
| 분류 / categories | 카메라·노트북 등 분류명을 물품마다 반복 저장하지 않는다. |
| 물품 종류 / equipment | 모델명, 설명 등 같은 종류에 공통인 정보를 관리한다. |
| 개별 물품 / equipment_units | 같은 모델도 관리번호와 정비 상태가 다르므로 실물 단위로 관리한다. |
| 대여 / rentals | 회원과 대여 시각·반납 예정 시각을 한 번만 저장한다. |
| 대여 상세 / rental_items | 한 대여의 여러 실물과 같은 실물의 반복 대여 이력을 연결한다. |
| 반납 / return_records | 대여 상세별 실제 반납 시각과 점검 결과를 저장하여 부분 반납을 지원한다. |
| 관심 / favorites (추가) | 회원과 물품 종류의 N:M 관계를 연결한다. |
| 후기 / reviews (추가) | 실제 대여·반납한 내역에 후기를 연결하여 작성 자격을 확인한다. |


# 4. ERD와 관계 정의

핵심 7개 테이블의 관계도다. 연결선의 1:N은 아래 표에서 최소 참여 수까지 구체화한다. PK는 기본키, FK는 외래키, UQ는 유일 제약을 뜻한다.

| 부모 → 자식 | 카디널리티와 필수 조건 |
| --- | --- |
| members → rentals | 회원 1명 : 대여 0..N건 / 대여는 반드시 회원 1명에 속함 |
| categories → equipment | 분류 1개 : 물품 종류 0..N개 / 종류는 반드시 분류 1개에 속함 |
| equipment → equipment_units | 물품 종류 1개 : 실물 0..N개 / 실물은 반드시 종류 1개에 속함 |
| rentals → rental_items | 대여 1건 : 상세 1..N개 / 최소 1개는 Service 트랜잭션으로 보장 |
| equipment_units → rental_items | 실물 1개 : 과거 대여 상세 0..N개 / 미반납은 최대 1개 |
| rental_items → return_records | 대여 상세 1개 : 반납 0..1개 / 반납은 반드시 상세 1개에 속함 |

추가 관계: members 1:N favorites, equipment 1:N favorites로 관심 물품의 N:M을 해소한다. rental_items 1:0..1 reviews이며 작성자는 rentals.member_id로 확인한다.


[ERD Mermaid 원본](./빌려쓰다_ERD.mmd)


# 5. 테이블 정의서 (1/3)

공통: 모든 PK와 FK는 BIGINT UNSIGNED로 통일한다. PK는 AUTO_INCREMENT다. 별도 NULL 허용 표시가 없는 컬럼은 NOT NULL이다. 상태 코드는 VARCHAR와 허용값 검증으로 관리한다.


## 5.1 members · 회원

가입·인증·대여자 정보를 관리한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| member_id | BIGINT UNSIGNED | PK | 회원 식별자 |
| login_id | VARCHAR(50) | UNIQUE | 로그인 아이디 |
| password_hash | VARCHAR(255) | - | 비밀번호 해시 |
| member_name | VARCHAR(50) | - | 회원 이름 |
| role | VARCHAR(10) | DEFAULT USER | USER / ADMIN |
| account_status | VARCHAR(10) | DEFAULT ACTIVE | ACTIVE / INACTIVE |
| created_at | DATETIME | - | 가입 시각 |

회원 삭제는 account_status를 INACTIVE로 변경한다. 비활성 계정은 로그인과 신규 대여를 제한한다.


## 5.2 categories · 물품 분류

물품 종류를 묶는 기준 정보를 관리한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| category_id | BIGINT UNSIGNED | PK | 분류 식별자 |
| category_name | VARCHAR(50) | UNIQUE | 카메라 / 노트북 등 |

이 분류를 참조하는 equipment가 존재하면 삭제할 수 없다.


## 5.3 equipment · 물품 종류

같은 모델의 공통 정보를 관리한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| equipment_id | BIGINT UNSIGNED | PK | 물품 종류 식별자 |
| category_id | BIGINT UNSIGNED | FK | categories 참조 |
| equipment_name | VARCHAR(100) | - | 모델명 또는 물품명 |
| description | TEXT | NULL 허용 | 사용 방법·구성 설명 |
| is_active | BOOLEAN | DEFAULT TRUE | 신규 대여 허용 여부 |
| created_at | DATETIME | - | 등록 시각 |

보유 수·대여 가능 수는 실물과 대여 이력으로 계산한다. 명칭이 같다는 이유만으로 중복 등록을 금지하지 않는다.


# 5. 테이블 정의서 (2/3)


## 5.4 equipment_units · 개별 물품

실제로 보유하고 빌려주는 실물 한 개를 한 행으로 관리한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| unit_id | BIGINT UNSIGNED | PK | 실물 식별자 |
| equipment_id | BIGINT UNSIGNED | FK | equipment 참조 |
| asset_code | VARCHAR(40) | UNIQUE | CAM-001 등 관리번호 |
| lifecycle_status | VARCHAR(15) | DEFAULT ACTIVE | ACTIVE / MAINTENANCE / RETIRED |
| created_at | DATETIME | - | 등록 시각 |

lifecycle_status에는 “대여 중”을 저장하지 않는다. 대여 여부는 미반납 대여 상세로 판단하며, 대여 이력이 있는 실물의 종류 변경은 금지한다.


## 5.5 rentals · 대여

한 회원에게 한 번에 인도한 대여 묶음을 관리한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| rental_id | BIGINT UNSIGNED | PK | 대여 식별자 |
| member_id | BIGINT UNSIGNED | FK | members 참조 |
| rented_at | DATETIME | - | 실제 인도 시각 |
| due_at | DATETIME | - | 전체 상세의 반납 예정 시각 |
| memo | VARCHAR(500) | NULL 허용 | 대여 메모 |

due_at > rented_at을 보장한다. 미반납·부분 반납·전체 반납 상태는 상세와 반납 기록을 집계해 계산한다. 반납 예정일 연장은 이번 범위에서 지원하지 않는다.


## 5.6 rental_items · 대여 상세

한 대여에 포함된 실물들을 연결하며, 부분 반납의 기준이 된다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| rental_item_id | BIGINT UNSIGNED | PK | 대여 상세 식별자 |
| rental_id | BIGINT UNSIGNED | FK | rentals 참조 |
| unit_id | BIGINT UNSIGNED | FK | equipment_units 참조 |

UNIQUE(rental_id, unit_id): 같은 대여 안에 같은 실물이 중복되지 않는다. unit_id 단독 UNIQUE는 두지 않아 과거 반납 후 재대여를 허용한다. 동시 미반납 중복은 트랜잭션으로 방지한다.


# 5. 테이블 정의서 (3/3)


## 5.7 return_records · 반납

대여 상세마다 실제 반납 시각과 점검 결과를 기록한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| return_id | BIGINT UNSIGNED | PK | 반납 식별자 |
| rental_item_id | BIGINT UNSIGNED | FK + UNIQUE | rental_items 참조 |
| returned_at | DATETIME | - | 실제 반납 시각 |
| condition_code | VARCHAR(10) | - | NORMAL / DAMAGED |
| memo | VARCHAR(500) | NULL 허용 | 파손 등 점검 메모 |

UNIQUE(rental_item_id)로 이중 반납을 차단한다. returned_at >= rentals.rented_at은 여러 테이블을 비교하므로 Service에서 검증한다.


## 5.8 favorites · 관심 물품 [추가]

회원과 물품 종류의 N:M 관계를 연결한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| member_id | BIGINT UNSIGNED | PK 일부 + FK | members 참조 |
| equipment_id | BIGINT UNSIGNED | PK 일부 + FK | equipment 참조 |
| created_at | DATETIME | - | 등록 시각 |

복합 PK(member_id, equipment_id)로 동일 관심 등록을 방지한다. 관심 해제는 해당 행을 삭제한다.


## 5.9 reviews · 대여 후기 [추가]

반납을 마친 대여 상세에 후기를 연결한다.

| 컬럼 | 자료형 | 키 / 제약 | 설명 |
| --- | --- | --- | --- |
| review_id | BIGINT UNSIGNED | PK | 후기 식별자 |
| rental_item_id | BIGINT UNSIGNED | FK + UNIQUE | rental_items 참조 |
| rating | TINYINT UNSIGNED | 1~5 | 평점 |
| content | VARCHAR(1000) | - | 후기 내용 |
| created_at | DATETIME | - | 최초 작성 시각 |
| updated_at | DATETIME | - | 마지막 수정 시각 |

작성자와 물품 ID를 중복 저장하지 않는다. 로그인 회원이 대여자이고 해당 상세의 반납 기록이 존재할 때만 작성할 수 있다. 한 회원이 같은 물품을 여러 번 빌리면 각 대여 상세에 후기 작성이 가능하다.


# 6. 무결성·정규화·조회 설계


## 6.1 제약 조건과 삭제 정책

- DB 제약: 모든 FK의 참조 무결성, 아이디·분류명·관리번호 중복 금지, 동일 대여 내 실물 중복 금지, 이중 반납·후기 중복 금지를 보장한다.
- 값 제약: role, account_status, lifecycle_status, condition_code의 허용값과 rating 1~5, due_at > rented_at을 검증한다. CHECK를 사용하는 경우 실행 DB의 지원 여부와 실제 적용을 확인한다.
- Service 검증: 대여 상세 최소 1개, 활성 회원·물품·실물, 미반납 중복, 실제 반납 시각, 후기 작성 자격, 본인 정보 접근을 보장한다.
- 모든 FK는 ON DELETE RESTRICT로 설계한다. 대여·반납은 삭제하지 않고, 참조 없는 오등록 실물만 물리 삭제한다. 관심·후기는 사용자 기능에 따라 개별 삭제한다.


## 6.2 대여·반납 트랜잭션

대여: 트랜잭션 시작 → 회원·물품 종류 행과 선택 실물 행 잠금 → 상태·미반납 여부 재확인 → rentals 생성 → rental_items 일괄 생성 → 커밋. 하나라도 대여 불가하면 전체 롤백한다. 동일 실물을 요청한 경쟁 트랜잭션은 대기 후 다시 검사한다.

반납: 동일한 잠금 순서로 관련 회원·물품 종류·실물 행 잠금 → 대여자·미반납·시각 확인 → return_records 생성 → 파손이면 실물을 MAINTENANCE로 변경 → 커밋. 반납, 탈퇴, 종류 비활성화, 실물 상태 변경도 관련 행 잠금 규칙을 공유한다.

JDBC에서는 같은 Connection에서 자동 커밋을 끄고 처리하며, 예외 시 rollback한다. 잠금 읽기는 SELECT ... FOR UPDATE를 사용하고, 행은 “회원 → 물품 종류 ID 오름차순 → 실물 ID 오름차순” 순서로 잠가 교착 가능성을 줄인다. 미반납 재검사는 최신 데이터를 읽는 잠금 조회로 수행한다.


## 6.3 정규화와 파생 정보

물품 종류의 공통 정보와 실물 정보를 분리하고, 대여 헤더의 회원·일정을 상세에 반복하지 않는다. 대여와 실물의 N:M은 rental_items로 해소한다. 반납을 상세별로 분리하여 NULL이 많은 대여 행과 부분 반납 갱신 문제를 줄인다. 후기의 작성자·물품은 FK 경로로 알아낼 수 있으므로 중복 저장하지 않는다.

현재 대여 가능 수, 연체 여부, 전체 반납 여부는 조회 시 계산한다. 성능 측정으로 필요성이 확인되기 전에는 집계 수를 중복 저장하지 않는다.


## 6.4 주요 조회와 인덱스 후보

| 조회 시나리오 | 인덱스 후보와 근거 |
| --- | --- |
| 회원별 최신 대여 | rentals(member_id, rented_at): 회원 조건과 시각 정렬 |
| 실물의 대여 이력·미반납 확인 | rental_items(unit_id, rental_id), return_records의 UNIQUE(rental_item_id) |
| 종류별 사용 가능 실물 | equipment_units(equipment_id, lifecycle_status): 종류·관리 상태 필터 |
| 기한이 지난 미반납 조회 | rentals(due_at): 기한 후보 축소 후 상세·반납 조인 |
| 한 대여의 상세 조회 | UNIQUE(rental_id, unit_id)를 활용하며 동일 선두 인덱스 중복 방지 |

외래키 지원 인덱스와 자동 생성 인덱스를 먼저 확인한다. 인덱스는 후보이며, 충분한 더미 데이터에서 EXPLAIN으로 검증한다. 파생 조건인 “미반납” 자체는 위 인덱스 하나로 보장되지 않는다.


# 7. 구현·검증·최종 산출물


## 7.1 비기능적 요구사항

| 번호 | 요구사항 |
| --- | --- |
| NF501 | 테이블·컬럼은 영문 snake_case로 통일하고 ERD·정의서·DDL을 일치시킨다. |
| NF502 | Controller는 요청·응답, Service는 업무 규칙·트랜잭션, Repository는 JDBC SQL을 담당한다. |
| NF503 | 비밀번호를 평문으로 저장하지 않는다. 바인딩 SQL을 사용하고 서버에서 권한을 검증한다. |
| NF504 | 대여·반납 도중 오류가 발생하면 전체 처리를 롤백하고 이해할 수 있는 오류를 제공한다. |
| NF505 | 빈 DB에서 DDL → 더미 데이터 순서로 실행 가능하도록 실행 방법을 문서화한다. |


## 7.2 필수 검증 시나리오

| 시나리오 | 기대 결과 |
| --- | --- |
| 정상 대여 | 회원 A에게 카메라·삼각대 대여: 헤더 1건, 상세 2건 생성 |
| 부분 반납 | 삼각대만 반납: 반납 1건 생성, 카메라는 계속 미반납 |
| 재대여 | 반납된 삼각대는 다른 대여에서 다시 선택 가능 |
| 중복 대여 경쟁 | 서로 다른 두 요청이 같은 실물을 대여: 1건만 성공 |
| 중복·파손 반납 | 동일 상세 재반납은 거부. 파손 반납이면 즉시 정비 상태 |
| 상태·시간 제약 | 비활성 회원·종류, 정비·폐기 실물, 잘못된 예정일은 대여 거부 |
| 탈퇴와 권한 | 미반납 회원 탈퇴 거부. 타인 이력 접근·일반 회원 관리자 요청 거부 |
| 연체 경계 | 현재 시각 > 예정 시각인 미반납만 현재 연체로 분류 |
| 롤백 | 여러 실물 중 하나라도 실패하면 헤더와 상세 모두 남지 않음 |
| 후기 [추가] | 미반납·타인 대여 후기 거부, 동일 상세의 중복 후기 거부 |


## 7.3 작업 순서와 제출물

① 요구사항 확정 → ② 핵심 7개 ERD 작성 → ③ 테이블·제약·DDL 작성 → ④ 더미 데이터 삽입 → ⑤ 회원·물품 CRUD → ⑥ 대여·부분 반납 트랜잭션 → ⑦ 동시성·권한 검증 → ⑧ 추가·심화 기능 순서로 진행한다.

- 요구사항 정의서, ERD 이미지·편집 원본, 테이블 정의서, 정규화·인덱스 설계 근거
- schema.sql, seed.sql, 주요 조회 SQL 및 검증 시나리오 결과
- Controller / Service / Repository / DTO 및 JSP 구현 소스
- README: 실행 환경, DB 생성·초기화 방법, 계정 역할, 기능·화면 설명, 알려진 제한

더미 데이터 권장: 분류 3개, 물품 종류 6개, 실물 12개, 회원 5명, 대여 8건 이상. 미반납·부분 반납·전체 반납·현재 연체·파손 반납 사례를 모두 포함한다. 연체 확인용 시각은 테스트 기준 시각에 맞춰 생성한다.

제출 파일명 예시: DB_빌려쓰다_지역_반_성명1_성명2.zip. 제출 규칙은 실제 수업 안내에 맞춰 조정한다.


## 전체 ERD (Mermaid)

```mermaid
erDiagram
    members ||--o{ rentals : borrows
    categories ||--o{ equipment : groups
    equipment ||--o{ equipment_units : owns
    rentals ||--|{ rental_items : contains
    equipment_units ||--o{ rental_items : rented_as
    rental_items ||--o| return_records : returned_as
    members ||--o{ favorites : saves
    equipment ||--o{ favorites : saved_as
    rental_items ||--o| reviews : reviewed_as

    members {
        bigint member_id PK
        varchar login_id UK
        varchar password_hash
        varchar member_name
        varchar role
        varchar account_status
        datetime created_at
    }
    categories {
        bigint category_id PK
        varchar category_name UK
    }
    equipment {
        bigint equipment_id PK
        bigint category_id FK
        varchar equipment_name
        text description
        boolean is_active
        datetime created_at
    }
    equipment_units {
        bigint unit_id PK
        bigint equipment_id FK
        varchar asset_code UK
        varchar lifecycle_status
        datetime created_at
    }
    rentals {
        bigint rental_id PK
        bigint member_id FK
        datetime rented_at
        datetime due_at
        varchar memo
    }
    rental_items {
        bigint rental_item_id PK
        bigint rental_id FK "UQ pair: rental_id, unit_id"
        bigint unit_id FK
    }
    return_records {
        bigint return_id PK
        bigint rental_item_id FK,UK
        datetime returned_at
        varchar condition_code
        varchar memo
    }
    favorites {
        bigint member_id PK,FK
        bigint equipment_id PK,FK
        datetime created_at
    }
    reviews {
        bigint review_id PK
        bigint rental_item_id FK,UK
        tinyint rating
        varchar content
        datetime created_at
        datetime updated_at
    }
```
