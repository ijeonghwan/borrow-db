package kr.campus.service;

import kr.campus.domain.Actor;
import kr.campus.repository.*;
import static kr.campus.repository.Repository.*;
import java.sql.*;
import java.time.*;
import java.util.*;

public final class CampusService {
 public final Database db;
 public CampusService(Database db){this.db=db;}
 private static final ZoneId SEOUL=ZoneId.of("Asia/Seoul");
 private static LocalDateTime now(){return LocalDateTime.now(SEOUL).withNano(0);}
 public static String text(Map<String,String[]> p,String key,int max){String v=p.containsKey(key)?p.get(key)[0].trim():"";if(v.length()>max)throw new IllegalArgumentException("입력 길이를 확인해 주세요: "+key);return v;}
 private static String required(Map<String,String[]>p,String k,int max){var v=text(p,k,max);if(v.isBlank())throw new IllegalArgumentException("필수 항목을 입력해 주세요: "+k);return v;}
 public static long id(Map<String,String[]> p,String key){try{long n=Long.parseLong(text(p,key,20));if(n<=0)throw new Exception();return n;}catch(Exception e){throw new IllegalArgumentException("올바른 항목을 선택해 주세요: "+key);}}
 private static void check(boolean ok,String msg){if(!ok)throw new IllegalArgumentException(msg);}
 private static Map<String,Object> exists(Map<String,Object> r){check(r!=null,"대상을 찾을 수 없습니다.");return r;}
 private static long num(Map<String,Object>r,String k){return ((Number)r.get(k)).longValue();}
 private static boolean active(Object value){return Boolean.TRUE.equals(value)||value instanceof Number n&&n.intValue()==1;}
 private static void admin(Actor a){check(a!=null&&a.isAdmin(),"관리자 권한이 필요합니다.");}
 public Actor actor(long id)throws Exception {try(var c=db.open()){var r=one(c,"SELECT * FROM members WHERE member_id=? AND account_status='ACTIVE'",id);return r==null?null:new Actor(id,(String)r.get("member_name"),(String)r.get("role"));}}
 public Actor login(String login,String password)throws Exception {try(var c=db.open()){var r=one(c,"SELECT * FROM members WHERE login_id=? AND account_status='ACTIVE'",login);check(r!=null&&Passwords.verify(password,(String)r.get("password_hash")),"아이디 또는 비밀번호를 확인해 주세요.");return new Actor(num(r,"member_id"),(String)r.get("member_name"),(String)r.get("role"));}}
 public void signup(Map<String,String[]>p)throws Exception {
    String login=required(p,"login_id",50),password=required(p,"password",128),name=required(p,"member_name",50);
    check(login.matches("[A-Za-z0-9_]{4,50}"),"아이디는 영문·숫자·밑줄 4~50자로 입력해 주세요.");check(password.length()>=8,"비밀번호는 8자 이상이어야 합니다.");
    try(var c=db.open()){check(one(c,"SELECT member_id FROM members WHERE login_id=?",login)==null,"이미 사용 중인 아이디입니다.");insert(c,"INSERT INTO members(login_id,password_hash,member_name,role,account_status,created_at) VALUES(?,?,?,'USER','ACTIVE',?)",login,Passwords.hash(password),name,now());}
 }
 private List<Long> ids(Map<String,String[]>p,String key){var values=p.get(key);check(values!=null&&values.length>0&&values.length<=50,"1~50개 항목을 선택해 주세요.");var result=new TreeSet<Long>();for(var v:values){try{long n=Long.parseLong(v);check(n>0,"잘못된 식별자입니다.");check(result.add(n),"중복된 항목입니다.");}catch(NumberFormatException e){throw new IllegalArgumentException("잘못된 식별자입니다.");}}return new ArrayList<>(result);}
 private void lockMember(Connection c,long id)throws Exception {exists(one(c,"SELECT member_id FROM members WHERE member_id=? FOR UPDATE",id));}
 private boolean openUnit(Connection c,long id)throws Exception {return one(c,"SELECT ri.rental_item_id FROM rental_items ri LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id WHERE ri.unit_id=? AND rr.return_id IS NULL FOR UPDATE",id)!=null;}
 private void lockUnits(Connection c,List<Long>ids)throws Exception {
    var eq=new TreeSet<Long>();for(long uid:ids)eq.add(num(exists(one(c,"SELECT equipment_id FROM equipment_units WHERE unit_id=?",uid)),"equipment_id"));
    for(long eid:eq)exists(one(c,"SELECT equipment_id FROM equipment WHERE equipment_id=? FOR UPDATE",eid));
    for(long uid:new TreeSet<>(ids))exists(one(c,"SELECT unit_id FROM equipment_units WHERE unit_id=? FOR UPDATE",uid));
 }
 public long rent(Actor actor,long member,List<Long>units,LocalDateTime due,String memo)throws Exception {
    admin(actor);check(!units.isEmpty()&&units.size()<=50&&new HashSet<>(units).size()==units.size(),"대여 물품을 중복 없이 선택해 주세요.");
    return db.tx(c->{lockMember(c,member);lockUnits(c,units);var time=now();check(due.isAfter(time),"반납 예정일은 현재 시각 이후여야 합니다.");
        check("ACTIVE".equals(exists(one(c,"SELECT account_status FROM members WHERE member_id=?",member)).get("account_status")),"비활성 회원입니다.");
        for(long uid:units){var row=exists(one(c,"SELECT u.lifecycle_status,e.is_active FROM equipment_units u JOIN equipment e ON e.equipment_id=u.equipment_id WHERE u.unit_id=?",uid));check("ACTIVE".equals(row.get("lifecycle_status"))&&active(row.get("is_active"))&&!openUnit(c,uid),"이미 대여 중이거나 사용할 수 없는 물품입니다.");}
        long rid=insert(c,"INSERT INTO rentals(member_id,rented_at,due_at,memo) VALUES(?,?,?,?)",member,time,due,memo);
        for(long uid:units)insert(c,"INSERT INTO rental_items(rental_id,unit_id) VALUES(?,?)",rid,uid);return rid;
    });
 }
 public void returns(Actor actor,long rental,List<Long>items,String condition,String memo)throws Exception {
    admin(actor);check(Set.of("NORMAL","DAMAGED").contains(condition),"점검 결과를 선택해 주세요.");check(!items.isEmpty()&&new HashSet<>(items).size()==items.size(),"반납할 항목을 선택해 주세요.");
    db.tx(c->{var r=exists(one(c,"SELECT * FROM rentals WHERE rental_id=?",rental));lockMember(c,num(r,"member_id"));var units=new ArrayList<Long>();
        for(long iid:items)units.add(num(exists(one(c,"SELECT unit_id FROM rental_items WHERE rental_item_id=? AND rental_id=?",iid,rental)),"unit_id"));lockUnits(c,units);
        var time=now();check(!time.isBefore((r.get("rented_at") instanceof LocalDateTime dt ? dt : ((Timestamp)r.get("rented_at")).toLocalDateTime())),"반납 시각을 확인해 주세요.");
        for(long iid:items){check(one(c,"SELECT return_id FROM return_records WHERE rental_item_id=? FOR UPDATE",iid)==null,"이미 반납된 항목입니다.");insert(c,"INSERT INTO return_records(rental_item_id,returned_at,condition_code,memo) VALUES(?,?,?,?)",iid,time,condition,memo);}
        if("DAMAGED".equals(condition))for(long uid:units)update(c,"UPDATE equipment_units SET lifecycle_status='MAINTENANCE' WHERE unit_id=?",uid);return null;});
 }
 public void command(String action,Actor actor,Map<String,String[]>p)throws Exception {
    check(actor!=null,"로그인이 필요합니다.");
    if(action.equals("rent")){rent(actor,id(p,"member_id"),ids(p,"unit_id"),LocalDateTime.parse(required(p,"due_at",30)),text(p,"memo",500));return;}
    if(action.equals("return")){returns(actor,id(p,"rental_id"),ids(p,"item_id"),required(p,"condition_code",10),text(p,"memo",500));return;}
    db.tx(c->{switch(action){
     case "profile" -> {lockMember(c,actor.id());String name=required(p,"member_name",50);String password=text(p,"password",128);update(c,"UPDATE members SET member_name=? WHERE member_id=?",name,actor.id());if(!password.isEmpty()){check(password.length()>=8,"비밀번호는 8자 이상이어야 합니다.");check(Passwords.verify(required(p,"current_password",128),(String)one(c,"SELECT password_hash FROM members WHERE member_id=?",actor.id()).get("password_hash")),"현재 비밀번호를 확인해 주세요.");update(c,"UPDATE members SET password_hash=? WHERE member_id=?",Passwords.hash(password),actor.id());}}
     case "deactivate" -> {lockMember(c,actor.id());check(!actor.isAdmin(),"관리자 계정은 이 화면에서 탈퇴할 수 없습니다.");check(one(c,"SELECT ri.rental_item_id FROM rentals r JOIN rental_items ri ON ri.rental_id=r.rental_id LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id WHERE r.member_id=? AND rr.return_id IS NULL FOR UPDATE",actor.id())==null,"미반납 물품을 먼저 반납해 주세요.");update(c,"UPDATE members SET account_status='INACTIVE' WHERE member_id=?",actor.id());}
     case "category-save" -> {admin(actor);String name=required(p,"category_name",50);check(one(c,"SELECT category_id FROM categories WHERE category_name=? AND category_id<>?",name,text(p,"category_id",20).isBlank()?0L:id(p,"category_id"))==null,"이미 있는 분류명입니다.");if(text(p,"category_id",20).isBlank())insert(c,"INSERT INTO categories(category_name) VALUES(?)",name);else check(update(c,"UPDATE categories SET category_name=? WHERE category_id=?",name,id(p,"category_id"))==1,"분류가 없습니다.");}
     case "category-delete" -> {admin(actor);long cid=id(p,"category_id");exists(one(c,"SELECT category_id FROM categories WHERE category_id=? FOR UPDATE",cid));check(one(c,"SELECT equipment_id FROM equipment WHERE category_id=?",cid)==null,"물품 종류가 등록된 분류는 삭제할 수 없습니다.");update(c,"DELETE FROM categories WHERE category_id=?",cid);}
     case "equipment-save" -> {admin(actor);var name=required(p,"equipment_name",100);long cat=id(p,"category_id");exists(one(c,"SELECT category_id FROM categories WHERE category_id=?",cat));var desc=text(p,"description",5000);boolean enabled=p.containsKey("is_active");if(text(p,"equipment_id",20).isBlank())insert(c,"INSERT INTO equipment(category_id,equipment_name,description,is_active,created_at) VALUES(?,?,?,?,?)",cat,name,desc,enabled,now());else {long eid=id(p,"equipment_id");exists(one(c,"SELECT equipment_id FROM equipment WHERE equipment_id=? FOR UPDATE",eid));update(c,"UPDATE equipment SET category_id=?,equipment_name=?,description=?,is_active=? WHERE equipment_id=?",cat,name,desc,enabled,eid);}}
     case "unit-create" -> {admin(actor);long eid=id(p,"equipment_id");exists(one(c,"SELECT equipment_id FROM equipment WHERE equipment_id=? FOR UPDATE",eid));String code=required(p,"asset_code",40);check(one(c,"SELECT unit_id FROM equipment_units WHERE asset_code=?",code)==null,"이미 등록된 관리번호입니다.");insert(c,"INSERT INTO equipment_units(equipment_id,asset_code,lifecycle_status,created_at) VALUES(?,?,'ACTIVE',?)",eid,code,now());}
     case "unit-status" -> {admin(actor);long uid=id(p,"unit_id");var status=required(p,"lifecycle_status",15);check(Set.of("ACTIVE","MAINTENANCE","RETIRED").contains(status),"상태가 올바르지 않습니다.");lockUnits(c,List.of(uid));check(!openUnit(c,uid),"대여 중에는 상태를 변경할 수 없습니다.");update(c,"UPDATE equipment_units SET lifecycle_status=? WHERE unit_id=?",status,uid);}
     case "unit-delete" -> {admin(actor);long uid=id(p,"unit_id");lockUnits(c,List.of(uid));check(one(c,"SELECT rental_item_id FROM rental_items WHERE unit_id=?",uid)==null,"대여 이력이 있는 실물은 폐기 상태로 변경해 주세요.");update(c,"DELETE FROM equipment_units WHERE unit_id=?",uid);}
     case "favorite-add" -> {long eid=id(p,"equipment_id");check(active(exists(one(c,"SELECT is_active FROM equipment WHERE equipment_id=?",eid)).get("is_active")),"사용 종료된 물품은 관심 등록할 수 없습니다.");if(one(c,"SELECT member_id FROM favorites WHERE member_id=? AND equipment_id=?",actor.id(),eid)==null)update(c,"INSERT INTO favorites(member_id,equipment_id,created_at) VALUES(?,?,?)",actor.id(),eid,now());}
     case "favorite-remove" -> update(c,"DELETE FROM favorites WHERE member_id=? AND equipment_id=?",actor.id(),id(p,"equipment_id"));
     case "review-save","review-delete" -> {long iid=id(p,"rental_item_id");var r=exists(one(c,"SELECT r.member_id,rr.return_id FROM rental_items ri JOIN rentals r ON r.rental_id=ri.rental_id LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id WHERE ri.rental_item_id=?",iid));check(num(r,"member_id")==actor.id()&&r.get("return_id")!=null,"본인이 반납한 물품에만 후기를 남길 수 있습니다.");if(action.equals("review-delete"))update(c,"DELETE FROM reviews WHERE rental_item_id=?",iid);else {int rating=(int)id(p,"rating");check(rating<=5,"평점은 1~5점입니다.");String content=required(p,"content",1000);var old=one(c,"SELECT review_id FROM reviews WHERE rental_item_id=?",iid);if(old==null)insert(c,"INSERT INTO reviews(rental_item_id,rating,content,created_at,updated_at) VALUES(?,?,?,?,?)",iid,rating,content,now(),now());else update(c,"UPDATE reviews SET rating=?,content=?,updated_at=? WHERE rental_item_id=?",rating,content,now(),iid);}}
     default -> throw new IllegalArgumentException("지원하지 않는 요청입니다.");
    }return null;});
 }
 public Map<String,Object> page(String page,Actor actor,Map<String,String[]>p)throws Exception {
  try(var c=db.open()) {
   var data=new HashMap<String,Object>();
   data.put("categories",list(c,"SELECT * FROM categories ORDER BY category_name"));
   if(Set.of("catalog","favorites").contains(page)){
    String q=text(p,"q",100);String cat=text(p,"category",20);boolean fav=page.equals("favorites");check(!fav||actor!=null,"로그인이 필요합니다.");
    String sql="SELECT e.*,c.category_name,(SELECT COUNT(*) FROM equipment_units u WHERE u.equipment_id=e.equipment_id) total_count,(SELECT COUNT(*) FROM equipment_units u WHERE u.equipment_id=e.equipment_id AND u.lifecycle_status='ACTIVE' AND e.is_active=TRUE AND NOT EXISTS(SELECT 1 FROM v_open_rental_items o WHERE o.unit_id=u.unit_id)) available_count FROM equipment e JOIN categories c ON c.category_id=e.category_id WHERE e.equipment_name LIKE ?";
    var args=new ArrayList<Object>();args.add("%"+q+"%");if(actor==null||!actor.isAdmin())sql+=" AND e.is_active=TRUE";
    if(!cat.isBlank()){sql+=" AND e.category_id=?";try{args.add(Long.parseLong(cat));}catch(Exception ex){throw new IllegalArgumentException("분류를 확인해 주세요.");}}
    if(fav){sql+=" AND EXISTS(SELECT 1 FROM favorites f WHERE f.equipment_id=e.equipment_id AND f.member_id=?)";args.add(actor.id());}
    data.put("equipment",list(c,sql+" ORDER BY e.equipment_id",args.toArray()));
   }
   if(page.equals("detail")){
    long eid=id(p,"id");var e=exists(one(c,"SELECT e.*,c.category_name FROM equipment e JOIN categories c ON c.category_id=e.category_id WHERE equipment_id=?",eid));data.put("item",e);
    data.put("units",list(c,"SELECT u.*,a.availability FROM equipment_units u JOIN v_unit_availability a ON a.unit_id=u.unit_id WHERE u.equipment_id=? ORDER BY u.asset_code",eid));
    data.put("rating",one(c,"SELECT COUNT(rv.review_id) review_count,AVG(rv.rating) avg_rating FROM reviews rv JOIN rental_items ri ON ri.rental_item_id=rv.rental_item_id JOIN equipment_units u ON u.unit_id=ri.unit_id WHERE u.equipment_id=?",eid));
    data.put("reviews",list(c,"SELECT rv.rating,rv.content,rv.updated_at,m.member_name FROM reviews rv JOIN rental_items ri ON ri.rental_item_id=rv.rental_item_id JOIN rentals r ON r.rental_id=ri.rental_id JOIN members m ON m.member_id=r.member_id JOIN equipment_units u ON u.unit_id=ri.unit_id WHERE u.equipment_id=? ORDER BY rv.updated_at DESC",eid));
    data.put("favorite",actor!=null&&one(c,"SELECT member_id FROM favorites WHERE member_id=? AND equipment_id=?",actor.id(),eid)!=null);
   }
   if(Set.of("rentals","profile","new-rental","admin","stats").contains(page))check(actor!=null,"로그인이 필요합니다.");
   if(page.equals("rentals")){
    String sql="SELECT r.*,m.member_name,ri.rental_item_id,ri.unit_id,u.asset_code,e.equipment_name,rr.return_id,rr.returned_at,rr.condition_code,rv.rating,rv.content,CASE WHEN rr.return_id IS NULL AND r.due_at<? THEN TRUE ELSE FALSE END overdue,vs.rental_status,vs.total_count,vs.returned_count FROM rentals r JOIN members m ON m.member_id=r.member_id JOIN rental_items ri ON ri.rental_id=r.rental_id JOIN equipment_units u ON u.unit_id=ri.unit_id JOIN equipment e ON e.equipment_id=u.equipment_id LEFT JOIN return_records rr ON rr.rental_item_id=ri.rental_item_id LEFT JOIN reviews rv ON rv.rental_item_id=ri.rental_item_id JOIN v_rental_status vs ON vs.rental_id=r.rental_id";
    var time=now();var args=new ArrayList<Object>();args.add(time);sql+=" WHERE 1=1";if(!actor.isAdmin()){sql+=" AND r.member_id=?";args.add(actor.id());}
    if("true".equals(text(p,"overdue",10))){sql+=" AND rr.return_id IS NULL AND r.due_at<?";args.add(time);}
    if("true".equals(text(p,"open",10)))sql+=" AND rr.return_id IS NULL";
    data.put("rentals",list(c,sql+" ORDER BY r.rental_id DESC,ri.rental_item_id",args.toArray()));
   }
   if(page.equals("profile"))data.put("profile",one(c,"SELECT login_id,member_name,role FROM members WHERE member_id=?",actor.id()));
   if(page.equals("new-rental")){admin(actor);data.put("members",list(c,"SELECT member_id,member_name,login_id FROM members WHERE account_status='ACTIVE' ORDER BY member_name"));data.put("available",list(c,"SELECT u.unit_id,u.asset_code,e.equipment_name FROM equipment_units u JOIN equipment e ON e.equipment_id=u.equipment_id WHERE e.is_active=TRUE AND u.lifecycle_status='ACTIVE' AND NOT EXISTS(SELECT 1 FROM v_open_rental_items o WHERE o.unit_id=u.unit_id) ORDER BY e.equipment_name,u.asset_code"));data.put("defaultDue",now().plusDays(7).withSecond(0).withNano(0).toString());}
   if(page.equals("admin"))admin(actor);
   if(page.equals("stats")){admin(actor);var today=LocalDate.now(SEOUL);var from=text(p,"from",10).isBlank()?today.minusDays(30):LocalDate.parse(text(p,"from",10));var to=text(p,"to",10).isBlank()?today:LocalDate.parse(text(p,"to",10));check(!from.isAfter(to),"조회 기간을 확인해 주세요.");check(!to.isAfter(from.plusYears(1)),"조회 기간은 1년 이내로 선택해 주세요.");var start=from.atStartOfDay();var end=to.plusDays(1).atStartOfDay();data.put("from",from);data.put("to",to);
    data.put("stats",list(c,"SELECT e.equipment_name,c.category_name,COUNT(ri.rental_item_id) rental_count,(SELECT AVG(rv.rating) FROM reviews rv JOIN rental_items ri2 ON ri2.rental_item_id=rv.rental_item_id JOIN equipment_units u2 ON u2.unit_id=ri2.unit_id WHERE u2.equipment_id=e.equipment_id) avg_rating FROM equipment e JOIN categories c ON c.category_id=e.category_id LEFT JOIN equipment_units u ON u.equipment_id=e.equipment_id LEFT JOIN rental_items ri ON ri.unit_id=u.unit_id AND ri.rental_id IN(SELECT rental_id FROM rentals WHERE rented_at>=? AND rented_at<?) GROUP BY e.equipment_id,e.equipment_name,c.category_name ORDER BY rental_count DESC,e.equipment_id",start,end));
    data.put("summary",one(c,"SELECT COUNT(*) returned_count,COALESCE(SUM(CASE WHEN rr.returned_at>r.due_at THEN 1 ELSE 0 END),0) late_count,COALESCE(SUM(CASE WHEN rr.condition_code='DAMAGED' THEN 1 ELSE 0 END),0) damaged_count FROM return_records rr JOIN rental_items ri ON ri.rental_item_id=rr.rental_item_id JOIN rentals r ON r.rental_id=ri.rental_id WHERE rr.returned_at>=? AND rr.returned_at<?",start,end));
    data.put("current",one(c,"SELECT COUNT(o.rental_item_id) open_count,COALESCE(SUM(CASE WHEN r.due_at<? THEN 1 ELSE 0 END),0) overdue_count FROM v_open_rental_items o JOIN rentals r ON r.rental_id=o.rental_id",now()));
    data.put("units",list(c,"SELECT availability,COUNT(*) unit_count FROM v_unit_availability GROUP BY availability ORDER BY availability"));
   }
   return data;
  }
 }
}
