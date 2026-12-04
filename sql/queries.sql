-- 빌려쓰다 주요 조회 SQL (MySQL 8.4 / H2 MySQL 모드)
-- 연체 판단 기준 시각은 애플리케이션에서 한국 표준시로 바인딩한다.
-- Workbench에서 직접 실행할 때는 아래 변수를 원하는 기준 시각으로 바꾼다.
SET @now = CURRENT_TIMESTAMP;

-- =====================================================================
-- 1. 현황 조회 (F507, F510, F512)
-- =====================================================================

-- 1-1. 물품 종류별 보유·대여 가능 실물 수
SELECT e.equipment_id,e.equipment_name,c.category_name,
 COUNT(a.unit_id) total_count,
 COALESCE(SUM(CASE WHEN a.availability='AVAILABLE' THEN 1 ELSE 0 END),0) available_count
FROM equipment e JOIN categories c ON c.category_id=e.category_id
LEFT JOIN v_unit_availability a ON a.equipment_id=e.equipment_id
GROUP BY e.equipment_id,e.equipment_name,c.category_name
ORDER BY e.equipment_id;

-- 1-2. 현재 연체인 미반납 상세와 연체 일수
SELECT r.rental_id,m.member_name,e.equipment_name,u.asset_code,r.due_at,
 TIMESTAMPDIFF(DAY,r.due_at,@now) overdue_days
FROM v_open_rental_items o
JOIN rentals r ON r.rental_id=o.rental_id
JOIN members m ON m.member_id=r.member_id
JOIN equipment_units u ON u.unit_id=o.unit_id
JOIN equipment e ON e.equipment_id=u.equipment_id
WHERE r.due_at<@now
ORDER BY r.due_at,r.rental_id;

-- 1-3. 대여 묶음별 반납 진행 (미반납 / 부분 반납 / 전체 반납)
SELECT vs.rental_id,m.member_name,vs.rented_at,vs.due_at,vs.total_count,vs.returned_count,vs.rental_status
FROM v_rental_status vs JOIN members m ON m.member_id=vs.member_id
ORDER BY vs.rental_id;

-- 1-4. 회원별 최신 대여 이력 (idx_rentals_member_time 사용)
SELECT r.rental_id,r.rented_at,r.due_at,e.equipment_name,u.asset_code,rr.returned_at,rr.condition_code
FROM rentals r
JOIN rental_items ri ON ri.rental_id=r.rental_id
JOIN equipment_units u ON u.unit_id=ri.unit_id
JOIN equipment e ON e.equipment_id=u.equipment_id
LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
WHERE r.member_id=2
ORDER BY r.rented_at DESC,ri.rental_item_id;

-- 1-5. 실물 하나의 전체 대여 이력 (idx_items_unit_rental 사용)
SELECT u.asset_code,r.rental_id,m.member_name,r.rented_at,rr.returned_at,rr.condition_code,rr.memo
FROM equipment_units u
JOIN rental_items ri ON ri.unit_id=u.unit_id
JOIN rentals r ON r.rental_id=ri.rental_id
JOIN members m ON m.member_id=r.member_id
LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
WHERE u.asset_code='EQ-01-001'
ORDER BY r.rented_at;

-- =====================================================================
-- 2. 운영 통계 (F515)
-- =====================================================================

-- 2-1. 기간 내 물품 종류별 대여 수와 순위
SELECT e.equipment_name,COUNT(ri.rental_item_id) rental_count,
 RANK() OVER(ORDER BY COUNT(ri.rental_item_id) DESC) rental_rank
FROM equipment e
LEFT JOIN equipment_units u ON u.equipment_id=e.equipment_id
LEFT JOIN rental_items ri ON ri.unit_id=u.unit_id
 AND ri.rental_id IN(SELECT rental_id FROM rentals WHERE rented_at>='2026-10-01' AND rented_at<'2026-11-01')
GROUP BY e.equipment_id,e.equipment_name
ORDER BY rental_rank,e.equipment_id;

-- 2-2. 분류별 대여 수·지연 반납률·파손률
SELECT c.category_name,COUNT(ri.rental_item_id) rental_count,COUNT(rr.return_id) returned_count,
 ROUND(100.0*SUM(CASE WHEN rr.returned_at>r.due_at THEN 1 ELSE 0 END)/NULLIF(COUNT(rr.return_id),0),1) late_rate_pct,
 ROUND(100.0*SUM(CASE WHEN rr.condition_code='DAMAGED' THEN 1 ELSE 0 END)/NULLIF(COUNT(rr.return_id),0),1) damaged_rate_pct
FROM categories c
JOIN equipment e ON e.category_id=c.category_id
JOIN equipment_units u ON u.equipment_id=e.equipment_id
JOIN rental_items ri ON ri.unit_id=u.unit_id
JOIN rentals r ON r.rental_id=ri.rental_id
LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
GROUP BY c.category_id,c.category_name
ORDER BY rental_count DESC;

-- 2-3. 물품 종류별 평균 평점과 후기 수
SELECT e.equipment_name,COUNT(rv.review_id) review_count,ROUND(AVG(rv.rating),2) avg_rating
FROM equipment e
LEFT JOIN equipment_units u ON u.equipment_id=e.equipment_id
LEFT JOIN rental_items ri ON ri.unit_id=u.unit_id
LEFT JOIN reviews rv ON rv.rental_item_id=ri.rental_item_id
GROUP BY e.equipment_id,e.equipment_name
ORDER BY avg_rating DESC,review_count DESC;

-- 2-4. 회원별 대여·지연 반납 횟수 (관리자 상담용)
SELECT m.login_id,m.member_name,COUNT(ri.rental_item_id) item_count,
 SUM(CASE WHEN rr.returned_at>r.due_at THEN 1 ELSE 0 END) late_returns,
 SUM(CASE WHEN rr.return_id IS NULL AND r.due_at<@now THEN 1 ELSE 0 END) overdue_now
FROM members m
LEFT JOIN rentals r ON r.member_id=m.member_id
LEFT JOIN rental_items ri ON ri.rental_id=r.rental_id
LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
WHERE m.role='USER'
GROUP BY m.member_id,m.login_id,m.member_name
ORDER BY overdue_now DESC,late_returns DESC;

-- 2-5. 일자별 반납 건수 (idx_returns_time 사용)
SELECT CAST(rr.returned_at AS DATE) return_date,COUNT(*) returned_count,
 SUM(CASE WHEN rr.returned_at>r.due_at THEN 1 ELSE 0 END) late_count
FROM return_records rr
JOIN rental_items ri ON ri.rental_item_id=rr.rental_item_id
JOIN rentals r ON r.rental_id=ri.rental_id
WHERE rr.returned_at>='2026-10-01' AND rr.returned_at<'2026-11-01'
GROUP BY CAST(rr.returned_at AS DATE)
ORDER BY return_date;

-- =====================================================================
-- 3. 무결성 점검 — 모든 쿼리의 결과가 0행(또는 0)이어야 정상이다.
--    DB 제약으로 막을 수 없는 여러 테이블 규칙을 Service가 지켰는지 확인한다.
-- =====================================================================

-- 3-1. 한 실물에 미반납 대여가 2건 이상 (동시 대여 방지 규칙)
SELECT unit_id,COUNT(*) open_count FROM v_open_rental_items GROUP BY unit_id HAVING COUNT(*)>1;

-- 3-2. 상세가 없는 대여 헤더 (대여 1건 = 상세 1개 이상)
SELECT r.rental_id FROM rentals r WHERE NOT EXISTS(SELECT 1 FROM rental_items ri WHERE ri.rental_id=r.rental_id);

-- 3-3. 대여 시각보다 이른 반납
SELECT rr.return_id,r.rented_at,rr.returned_at
FROM return_records rr JOIN rental_items ri ON ri.rental_item_id=rr.rental_item_id JOIN rentals r ON r.rental_id=ri.rental_id
WHERE rr.returned_at<r.rented_at;

-- 3-4. 반납 기록이 없는 대여 상세에 달린 후기 (작성 자격)
SELECT rv.review_id FROM reviews rv LEFT JOIN return_records rr ON rr.rental_item_id=rv.rental_item_id
WHERE rr.return_id IS NULL;

-- 3-5. 대여 중인데 정비·폐기 상태인 실물
SELECT u.unit_id,u.asset_code,u.lifecycle_status FROM equipment_units u
WHERE u.lifecycle_status<>'ACTIVE' AND EXISTS(SELECT 1 FROM v_open_rental_items o WHERE o.unit_id=u.unit_id);

-- 3-6. 미반납 물품이 남은 비활성(탈퇴) 회원
SELECT DISTINCT m.member_id,m.login_id FROM members m
JOIN rentals r ON r.member_id=m.member_id JOIN v_open_rental_items o ON o.rental_id=r.rental_id
WHERE m.account_status='INACTIVE';

-- 3-7. 파손 반납이 마지막 이력인데 정비 처리 없이 ACTIVE로 남은 실물 (참고용: 정비 후 복구했다면 정상)
SELECT u.asset_code,rr.returned_at FROM equipment_units u
JOIN rental_items ri ON ri.unit_id=u.unit_id JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
WHERE rr.condition_code='DAMAGED' AND u.lifecycle_status='ACTIVE'
 AND rr.returned_at=(SELECT MAX(rr2.returned_at) FROM rental_items ri2 JOIN return_records rr2 ON rr2.rental_item_id=ri2.rental_item_id WHERE ri2.unit_id=u.unit_id);

-- =====================================================================
-- 4. 실행 계획 확인 (MySQL) — 인덱스 후보가 실제로 쓰이는지 검증한다.
-- =====================================================================
EXPLAIN SELECT r.rental_id,r.rented_at FROM rentals r WHERE r.member_id=2 ORDER BY r.rented_at DESC;
EXPLAIN SELECT ri.rental_item_id FROM rental_items ri LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id WHERE ri.unit_id=1 AND rr.return_id IS NULL;
EXPLAIN SELECT r.rental_id FROM rentals r WHERE r.due_at<@now;
EXPLAIN SELECT COUNT(*) FROM return_records WHERE returned_at>='2026-10-01' AND returned_at<'2026-11-01';
