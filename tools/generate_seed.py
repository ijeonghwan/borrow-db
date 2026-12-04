from pathlib import Path
import base64,hashlib,secrets
root=Path(__file__).resolve().parents[1]
def hashed(password):
    salt=secrets.token_bytes(16)
    return '210000:'+base64.b64encode(salt).decode()+':'+base64.b64encode(hashlib.pbkdf2_hmac('sha256',password.encode(),salt,210000)).decode()
# 고정 시각을 사용해 가입·등록 시각이 대여 이력보다 앞서도록 한다.
REGISTERED="'2026-09-01 09:00:00'"
sql=[]
members=[('admin','DemoAdmin!2026','관리자','ADMIN'),('student','DemoUser!2026','김싸피','USER'),('student2','DemoUser!2026','이공유','USER'),('student3','DemoUser!2026','박캠퍼스','USER'),('student4','DemoUser!2026','정프로젝트','USER')]
for login,pw,name,role in members:sql.append(f"INSERT INTO members(login_id,password_hash,member_name,role,account_status,created_at) VALUES('{login}','{hashed(pw)}','{name}','{role}','ACTIVE',{REGISTERED});")
for name in ['촬영 장비','컴퓨터·주변기기','프로젝트 도구']:sql.append(f"INSERT INTO categories(category_name) VALUES('{name}');")
items=[(1,'소니 A6400 카메라','팀 프로젝트의 순간을 선명하게. 렌즈와 배터리가 함께 제공됩니다.'),(1,'맨프로토 삼각대','흔들림 없는 촬영을 위한 가벼운 삼각대입니다.'),(2,'LG 그램 노트북','발표와 공동 작업을 위한 16인치 노트북입니다.'),(2,'로지텍 무선 마우스','노트북과 함께 사용할 수 있는 휴대용 무선 마우스입니다.'),(3,'엡손 빔프로젝터','팀 발표와 소규모 상영에 사용할 수 있습니다.'),(3,'휴대용 화이트보드','아이디어를 정리하고 함께 그려보세요. 마커가 포함됩니다.')]
for i,(cat,name,desc) in enumerate(items,1):
 sql.append(f"INSERT INTO equipment(category_id,equipment_name,description,is_active,created_at) VALUES({cat},'{name}','{desc}',TRUE,{REGISTERED});")
 for j in range(1,3):sql.append(f"INSERT INTO equipment_units(equipment_id,asset_code,lifecycle_status,created_at) VALUES({i},'EQ-{i:02}-{j:03}','ACTIVE',{REGISTERED});")
# 9 rental headers, 11 items: open, partial, complete, overdue, late, damaged and not-yet-due examples.
for rid in range(1,9):
 day=rid+1
 sql.append(f"INSERT INTO rentals(member_id,rented_at,due_at,memo) VALUES({2+(rid%4)},'2026-10-{day:02} 10:00:00','2026-10-{day+7:02} 18:00:00','샘플 대여 {rid}');")
# 실행 시각 기준 진행 중(연체 아님) 대여: 어느 날 초기화해도 '미반납이지만 연체 아님' 사례가 존재한다.
sql.append("INSERT INTO rentals(member_id,rented_at,due_at,memo) VALUES(3,CURRENT_TIMESTAMP - INTERVAL '1' DAY,CURRENT_TIMESTAMP + INTERVAL '6' DAY,'샘플 대여 9 (진행 중)');")
for rid,uid in [(1,1),(1,3),(2,2),(3,5),(4,7),(5,9),(6,11),(7,4),(8,6),(8,8),(9,10)]:sql.append(f'INSERT INTO rental_items(rental_id,unit_id) VALUES({rid},{uid});')
for iid,day,cond,memo in [(2,5,'NORMAL','샘플 반납'),(3,6,'NORMAL','샘플 반납'),(4,15,'NORMAL','샘플 반납(기한 초과)'),(5,8,'NORMAL','샘플 반납'),(6,10,'DAMAGED','렌즈 커버 파손'),(7,11,'NORMAL','샘플 반납'),(8,12,'NORMAL','샘플 반납')]:sql.append(f"INSERT INTO return_records(rental_item_id,returned_at,condition_code,memo) VALUES({iid},'2026-10-{day:02} 12:00:00','{cond}','{memo}');")
sql.append("UPDATE equipment_units SET lifecycle_status='MAINTENANCE' WHERE unit_id=9;")
for mid,eid,day in [(2,1,10),(3,3,12),(4,5,14)]:sql.append(f"INSERT INTO favorites(member_id,equipment_id,created_at) VALUES({mid},{eid},'2026-10-{day:02} 09:00:00');")
for iid,rating,content,day in [(5,5,'팀 프로젝트에 유용하게 사용했어요.',9),(3,4,'화질이 좋고 배터리도 넉넉했어요.',7),(7,3,'잘 썼지만 마커가 조금 말라 있었어요.',12)]:sql.append(f"INSERT INTO reviews(rental_item_id,rating,content,created_at,updated_at) VALUES({iid},{rating},'{content}','2026-10-{day:02} 20:00:00','2026-10-{day:02} 20:00:00');")
(root/'src/main/resources/seed.sql').write_text('\n'.join(sql)+'\n',encoding='utf-8')
(root/'sql').mkdir(exist_ok=True)
for name in ['schema.sql','seed.sql']:(root/'sql'/name).write_bytes((root/'src/main/resources'/name).read_bytes())
