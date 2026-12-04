"""Run against a disposable demo DB: python tools/http_smoke.py [base URL]."""
import sys,urllib.request,urllib.parse,http.cookiejar,re
base=sys.argv[1] if len(sys.argv)>1 else 'http://127.0.0.1:8080'
jar=http.cookiejar.CookieJar();client=urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
def get(page):
 with client.open(base+'/app/'+page) as r:
  assert r.status==200
  return r.read().decode('utf-8')
def post(action,fields,page='login'):
 html=get(page);token=re.search(r'name="csrf" value="([^"]+)"',html).group(1)
 payload=urllib.parse.urlencode({'csrf':token,'action':action,**fields},doseq=True).encode()
 with client.open(base+'/app/action',payload) as r:
  result=r.read().decode('utf-8');assert 'class="error"' not in result,result[:300];return result
assert '소니 A6400' in get('catalog')
assert '가입' in get('signup')
post('login',{'login_id':'admin','password':'DemoAdmin!2026'})
for page in ['catalog','detail?id=1','new-rental','admin','stats','rentals','profile','favorites']:
 get(page);print('PASS GET',page)
post('category-save',{'category_name':'HTTP 검증 분류'},'admin')
post('rent',{'member_id':'2','unit_id':['2','3'],'due_at':'2027-01-01T18:00','memo':'HTTP smoke'},'new-rental')
html=get('rentals')
rid=re.search(r'name="rental_id" value="(\d+)"',html).group(1)
iid=re.search(r'name="item_id" value="(\d+)"',html).group(1)
post('return',{'rental_id':rid,'item_id':iid,'condition_code':'NORMAL','memo':'HTTP smoke'},'rentals')
post('logout',{},'profile')
post('login',{'login_id':'student','password':'DemoUser!2026'})
post('review-save',{'rental_item_id':iid,'rating':'5','content':'정상 동작 확인'},'rentals')
assert '정상 동작 확인' in get('rentals')
try:client.open(base+'/app/action',urllib.parse.urlencode({'action':'logout','csrf':'invalid'}).encode());raise AssertionError('CSRF accepted')
except urllib.error.HTTPError as e:assert e.code==403
try:get('admin');raise AssertionError('Admin allowed')
except urllib.error.HTTPError as e:assert e.code==400
print('PASS HTTP login / category / rental / partial return / review / CSRF / permission')
