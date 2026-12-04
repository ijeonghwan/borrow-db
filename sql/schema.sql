CREATE TABLE IF NOT EXISTS members (
 member_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY, login_id VARCHAR(50) NOT NULL UNIQUE,
 password_hash VARCHAR(255) NOT NULL, member_name VARCHAR(50) NOT NULL,
 role VARCHAR(10) NOT NULL DEFAULT 'USER' CHECK(role IN('USER','ADMIN')),
 account_status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE' CHECK(account_status IN('ACTIVE','INACTIVE')),
 created_at DATETIME NOT NULL
);
CREATE TABLE IF NOT EXISTS categories (category_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,category_name VARCHAR(50) NOT NULL UNIQUE);
CREATE TABLE IF NOT EXISTS equipment (
 equipment_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,category_id BIGINT UNSIGNED NOT NULL,
 equipment_name VARCHAR(100) NOT NULL,description TEXT,is_active BOOLEAN NOT NULL DEFAULT TRUE,created_at DATETIME NOT NULL,
 FOREIGN KEY(category_id) REFERENCES categories(category_id) ON DELETE RESTRICT
);
CREATE TABLE IF NOT EXISTS equipment_units (
 unit_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,equipment_id BIGINT UNSIGNED NOT NULL,asset_code VARCHAR(40) NOT NULL UNIQUE,
 lifecycle_status VARCHAR(15) NOT NULL DEFAULT 'ACTIVE' CHECK(lifecycle_status IN('ACTIVE','MAINTENANCE','RETIRED')),created_at DATETIME NOT NULL,
 FOREIGN KEY(equipment_id) REFERENCES equipment(equipment_id) ON DELETE RESTRICT,
 INDEX idx_units_equipment_status(equipment_id,lifecycle_status)
);
CREATE TABLE IF NOT EXISTS rentals (
 rental_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,member_id BIGINT UNSIGNED NOT NULL,rented_at DATETIME NOT NULL,due_at DATETIME NOT NULL,memo VARCHAR(500),
 FOREIGN KEY(member_id) REFERENCES members(member_id) ON DELETE RESTRICT,CHECK(due_at>rented_at),INDEX idx_rentals_member_time(member_id,rented_at),INDEX idx_rentals_due(due_at)
);
CREATE TABLE IF NOT EXISTS rental_items (
 rental_item_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,rental_id BIGINT UNSIGNED NOT NULL,unit_id BIGINT UNSIGNED NOT NULL,
 UNIQUE(rental_id,unit_id),FOREIGN KEY(rental_id) REFERENCES rentals(rental_id) ON DELETE RESTRICT,
 FOREIGN KEY(unit_id) REFERENCES equipment_units(unit_id) ON DELETE RESTRICT,INDEX idx_items_unit_rental(unit_id,rental_id)
);
CREATE TABLE IF NOT EXISTS return_records (
 return_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,rental_item_id BIGINT UNSIGNED NOT NULL UNIQUE,returned_at DATETIME NOT NULL,
 condition_code VARCHAR(10) NOT NULL CHECK(condition_code IN('NORMAL','DAMAGED')),memo VARCHAR(500),
 FOREIGN KEY(rental_item_id) REFERENCES rental_items(rental_item_id) ON DELETE RESTRICT,INDEX idx_returns_time(returned_at)
);
CREATE TABLE IF NOT EXISTS favorites (
 member_id BIGINT UNSIGNED NOT NULL,equipment_id BIGINT UNSIGNED NOT NULL,created_at DATETIME NOT NULL,PRIMARY KEY(member_id,equipment_id),
 FOREIGN KEY(member_id) REFERENCES members(member_id) ON DELETE RESTRICT,FOREIGN KEY(equipment_id) REFERENCES equipment(equipment_id) ON DELETE RESTRICT
);
CREATE TABLE IF NOT EXISTS reviews (
 review_id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,rental_item_id BIGINT UNSIGNED NOT NULL UNIQUE,
 rating TINYINT UNSIGNED NOT NULL CHECK(rating BETWEEN 1 AND 5),content VARCHAR(1000) NOT NULL,created_at DATETIME NOT NULL,updated_at DATETIME NOT NULL,
 FOREIGN KEY(rental_item_id) REFERENCES rental_items(rental_item_id) ON DELETE RESTRICT
);
-- 파생 정보 뷰: 저장하지 않고 이력에서 계산한다. 시각 비교(연체)는 애플리케이션 기준 시각을 바인딩하므로 뷰에 두지 않는다.
CREATE OR REPLACE VIEW v_open_rental_items AS
SELECT ri.rental_item_id,ri.rental_id,ri.unit_id
FROM rental_items ri LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
WHERE rr.return_id IS NULL;
CREATE OR REPLACE VIEW v_unit_availability AS
SELECT u.unit_id,u.equipment_id,u.asset_code,u.lifecycle_status,
 CASE WHEN u.lifecycle_status<>'ACTIVE' THEN u.lifecycle_status WHEN e.is_active=FALSE THEN 'INACTIVE'
  WHEN EXISTS(SELECT 1 FROM v_open_rental_items o WHERE o.unit_id=u.unit_id) THEN 'RENTED' ELSE 'AVAILABLE' END availability
FROM equipment_units u JOIN equipment e ON e.equipment_id=u.equipment_id;
CREATE OR REPLACE VIEW v_rental_status AS
SELECT r.rental_id,r.member_id,r.rented_at,r.due_at,COUNT(ri.rental_item_id) total_count,COUNT(rr.return_id) returned_count,
 CASE WHEN COUNT(rr.return_id)=0 THEN 'OPEN' WHEN COUNT(rr.return_id)<COUNT(ri.rental_item_id) THEN 'PARTIAL' ELSE 'RETURNED' END rental_status
FROM rentals r JOIN rental_items ri ON ri.rental_id=r.rental_id LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id
GROUP BY r.rental_id,r.member_id,r.rented_at,r.due_at;
