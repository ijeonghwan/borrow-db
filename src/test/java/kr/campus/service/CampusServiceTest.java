package kr.campus.service;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static kr.campus.repository.Repository.*;
import kr.campus.repository.Database;
import kr.campus.domain.Actor;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

class CampusServiceTest {
 Database db;CampusService s;Actor admin=new Actor(1,"관리자","ADMIN"),user=new Actor(2,"학생","USER");
 String schema;
 @BeforeEach void setup()throws Exception {
  String server=System.getenv("TEST_MYSQL_SERVER");
  if(server==null)db=new Database("jdbc:h2:mem:test"+UUID.randomUUID()+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
  else {schema="borrow_test_"+UUID.randomUUID().toString().replace("-","");try(var c=java.sql.DriverManager.getConnection(server,"root","")){update(c,"CREATE DATABASE "+schema+" CHARACTER SET utf8mb4");}db=new Database(server+schema,"root","");}
  db.initialize();s=new CampusService(db);
 }
 @AfterEach void cleanup()throws Exception {if(schema!=null){try(var c=java.sql.DriverManager.getConnection(System.getenv("TEST_MYSQL_SERVER"),"root","")){update(c,"DROP DATABASE "+schema);}}}
 long count(String table)throws Exception {try(var c=db.open()){return ((Number)one(c,"SELECT COUNT(*) n FROM "+table).get("n")).longValue();}}
 long item(long rental,long unit)throws Exception {try(var c=db.open()){return ((Number)one(c,"SELECT rental_item_id FROM rental_items WHERE rental_id=? AND unit_id=?",rental,unit).get("rental_item_id")).longValue();}}
 static Map<String,String[]> params(String... pairs){var p=new HashMap<String,String[]>();for(int i=0;i<pairs.length;i+=2)p.put(pairs[i],new String[]{pairs[i+1]});return p;}
 @Test void loginAndSignup()throws Exception {assertTrue(s.login("admin","DemoAdmin!2026").isAdmin());assertThrows(IllegalArgumentException.class,()->s.login("admin","wrong"));s.signup(params("login_id","new_user","password","Password123!","member_name","신규"));assertFalse(s.login("new_user","Password123!").isAdmin());}
 @Test void partialReturnAndRerent()throws Exception {long r=s.rent(admin,2,List.of(2L,3L),LocalDateTime.now().plusDays(1),"");s.returns(admin,r,List.of(item(r,3)),"NORMAL","");assertThrows(IllegalArgumentException.class,()->s.rent(admin,3,List.of(2L),LocalDateTime.now().plusDays(1),""));assertTrue(s.rent(admin,3,List.of(3L),LocalDateTime.now().plusDays(1),"")>r);}
 @Test void duplicateReturnRejected()throws Exception {long r=s.rent(admin,2,List.of(2L),LocalDateTime.now().plusDays(1),"");long i=item(r,2);s.returns(admin,r,List.of(i),"NORMAL","");assertThrows(IllegalArgumentException.class,()->s.returns(admin,r,List.of(i),"NORMAL",""));}
 @Test void damagedReturnDisablesUnit()throws Exception {long r=s.rent(admin,2,List.of(2L),LocalDateTime.now().plusDays(1),"");s.returns(admin,r,List.of(item(r,2)),"DAMAGED","");assertThrows(IllegalArgumentException.class,()->s.rent(admin,3,List.of(2L),LocalDateTime.now().plusDays(1),""));}
 @Test void failedBasketRollsBack()throws Exception {long before=count("rentals");assertThrows(IllegalArgumentException.class,()->s.rent(admin,2,List.of(2L,1L),LocalDateTime.now().plusDays(1),""));assertEquals(before,count("rentals"));}
 @Test void concurrentRentalOnlyOneSucceeds()throws Exception {var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);try{var participant=new java.util.concurrent.atomic.AtomicLong(2);Callable<Boolean> task=()->{long member=participant.incrementAndGet();start.await();try{s.rent(admin,member,List.of(2L),LocalDateTime.now().plusDays(1),"");return true;}catch(IllegalArgumentException e){return false;}};var a=pool.submit(task);var b=pool.submit(task);start.countDown();assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));}finally{pool.shutdownNow();}}
 @Test void permissionsAndDates()throws Exception {assertThrows(IllegalArgumentException.class,()->s.rent(user,2,List.of(2L),LocalDateTime.now().plusDays(1),""));assertThrows(IllegalArgumentException.class,()->s.rent(admin,2,List.of(2L),LocalDateTime.now().minusDays(1),""));assertThrows(IllegalArgumentException.class,()->s.page("admin",user,Map.of()));}
 @Test void reviewRequiresOwnerAndReturn()throws Exception {long reviews=count("reviews");long r=s.rent(admin,2,List.of(2L),LocalDateTime.now().plusDays(1),"");String i=""+item(r,2);var p=params("rental_item_id",i,"rating","5","content","좋아요");assertThrows(IllegalArgumentException.class,()->s.command("review-save",user,p));s.returns(admin,r,List.of(Long.parseLong(i)),"NORMAL","");assertThrows(IllegalArgumentException.class,()->s.command("review-save",new Actor(3,"타인","USER"),p));s.command("review-save",user,p);s.command("review-save",user,p);assertEquals(reviews+1,count("reviews"));}
 @Test void cannotDeactivateWithOpenRental()throws Exception {s.rent(admin,2,List.of(2L),LocalDateTime.now().plusDays(1),"");assertThrows(IllegalArgumentException.class,()->s.command("deactivate",user,Map.of()));}
 long favorites(long member)throws Exception {try(var c=db.open()){return ((Number)one(c,"SELECT COUNT(*) n FROM favorites WHERE member_id=?",member).get("n")).longValue();}}
 @Test void favoriteIsUnique()throws Exception {s.command("favorite-add",user,params("equipment_id","1"));s.command("favorite-add",user,params("equipment_id","1"));assertEquals(1,favorites(2));s.command("favorite-remove",user,params("equipment_id","1"));assertEquals(0,favorites(2));}
 @Test void pageQueriesExecute()throws Exception {for(String page:List.of("catalog","favorites","profile","rentals","admin","new-rental","stats"))assertNotNull(s.page(page,admin,Map.of()));assertNotNull(s.page("detail",admin,params("id","1")));}
 @Test void crossRentalReturnRollsBack()throws Exception {long r=s.rent(admin,2,List.of(2L,3L),LocalDateTime.now().plusDays(1),"");long before=count("return_records");assertThrows(IllegalArgumentException.class,()->s.returns(admin,r,List.of(item(r,2),1L),"NORMAL",""));assertEquals(before,count("return_records"));}
 @Test void friendlyValidationInsteadOfSqlErrors()throws Exception {
  assertThrows(IllegalArgumentException.class,()->s.signup(params("login_id","student","password","Password123!","member_name","중복")));
  assertThrows(IllegalArgumentException.class,()->s.command("category-delete",admin,params("category_id","1")));
  assertThrows(IllegalArgumentException.class,()->s.command("category-save",admin,params("category_name","촬영 장비")));
  assertThrows(IllegalArgumentException.class,()->s.command("unit-create",admin,params("equipment_id","1","asset_code","EQ-01-001")));
  s.command("category-save",admin,params("category_name","임시 분류"));long before=count("categories");
  long cid;try(var c=db.open()){cid=((Number)one(c,"SELECT category_id FROM categories WHERE category_name='임시 분류'").get("category_id")).longValue();}
  s.command("category-delete",admin,params("category_id",""+cid));assertEquals(before-1,count("categories"));
 }
 @Test void inactiveEquipmentCannotBeFavorited()throws Exception {
  s.command("equipment-save",admin,params("equipment_id","2","category_id","1","equipment_name","맨프로토 삼각대","description",""));
  assertThrows(IllegalArgumentException.class,()->s.command("favorite-add",user,params("equipment_id","2")));
 }
 @Test void viewsMatchRentalState()throws Exception {
  long r=s.rent(admin,2,List.of(2L,3L),LocalDateTime.now().plusDays(1),"");
  try(var c=db.open()){assertEquals("OPEN",one(c,"SELECT rental_status FROM v_rental_status WHERE rental_id=?",r).get("rental_status"));assertEquals("RENTED",one(c,"SELECT availability FROM v_unit_availability WHERE unit_id=2").get("availability"));}
  s.returns(admin,r,List.of(item(r,3)),"NORMAL","");
  try(var c=db.open()){var row=one(c,"SELECT rental_status,returned_count,total_count FROM v_rental_status WHERE rental_id=?",r);assertEquals("PARTIAL",row.get("rental_status"));assertEquals(1L,((Number)row.get("returned_count")).longValue());assertEquals("AVAILABLE",one(c,"SELECT availability FROM v_unit_availability WHERE unit_id=3").get("availability"));}
  s.returns(admin,r,List.of(item(r,2)),"DAMAGED","");
  try(var c=db.open()){assertEquals("RETURNED",one(c,"SELECT rental_status FROM v_rental_status WHERE rental_id=?",r).get("rental_status"));assertEquals("MAINTENANCE",one(c,"SELECT availability FROM v_unit_availability WHERE unit_id=2").get("availability"));}
 }
 @Test void seedCoversRequiredCasesAndStatsAreConsistent()throws Exception {
  var page=s.page("rentals",admin,params("overdue","true"));var open=s.page("rentals",admin,params("open","true"));
  @SuppressWarnings("unchecked") var overdue=(List<Map<String,Object>>)page.get("rentals");@SuppressWarnings("unchecked") var openRows=(List<Map<String,Object>>)open.get("rentals");
  assertFalse(overdue.isEmpty());assertTrue(openRows.size()>overdue.size(),"미반납이지만 연체가 아닌 샘플이 필요합니다.");
  var stats=s.page("stats",admin,params("from","2026-10-01","to","2026-10-31"));
  @SuppressWarnings("unchecked") var current=(Map<String,Object>)stats.get("current");
  assertEquals(openRows.size(),((Number)current.get("open_count")).intValue());assertEquals(overdue.size(),((Number)current.get("overdue_count")).intValue());
  @SuppressWarnings("unchecked") var summary=(Map<String,Object>)stats.get("summary");
  assertEquals(7,((Number)summary.get("returned_count")).intValue());assertEquals(1,((Number)summary.get("damaged_count")).intValue());assertEquals(1,((Number)summary.get("late_count")).intValue());
  try(var c=db.open()){var statuses=list(c,"SELECT DISTINCT rental_status FROM v_rental_status");assertEquals(3,statuses.size());}
 }
 @Test void analysisScriptRunsAndIntegrityChecksAreEmpty()throws Exception {
  var sql=java.nio.file.Files.readString(java.nio.file.Path.of("sql","queries.sql"));
  try(var c=db.open()){int section=0;for(String part:sql.split(";")){
   if(part.contains("-- 3. 무결성 점검"))section=3;else if(part.contains("-- 4. 실행 계획"))section=4;
   String stmt=part.strip();if(stmt.lines().allMatch(l->l.isBlank()||l.strip().startsWith("--")))continue;
   try(var st=c.createStatement()){boolean rs=st.execute(stmt);if(rs&&section==3)try(var r=st.getResultSet()){assertFalse(r.next(),"무결성 점검 실패: "+stmt);}}
  }}
 }
}
