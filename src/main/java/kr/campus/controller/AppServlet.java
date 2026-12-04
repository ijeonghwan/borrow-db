package kr.campus.controller;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import kr.campus.domain.Actor;
import kr.campus.repository.Database;
import kr.campus.service.CampusService;
import java.io.*;
import java.util.*;
import java.sql.SQLException;

public final class AppServlet extends HttpServlet {
 private CampusService service;
 public void init()throws ServletException {try{TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));var db=Database.environment();db.initialize();service=new CampusService(db);}catch(Exception e){throw new ServletException(e);}}
 private String csrf(HttpServletRequest r){var s=r.getSession();if(s.getAttribute("csrf")==null)s.setAttribute("csrf",UUID.randomUUID().toString());return (String)s.getAttribute("csrf");}
 private Actor actor(HttpServletRequest r)throws Exception {Object id=r.getSession().getAttribute("uid");return id instanceof Long?service.actor((long)id):null;}
 protected void doGet(HttpServletRequest r,HttpServletResponse out)throws IOException,ServletException {
  out.setHeader("Cache-Control","no-store");out.setHeader("X-Content-Type-Options","nosniff");out.setHeader("Content-Security-Policy","default-src 'self'; style-src 'self'; script-src 'self'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'");
  String page=Optional.ofNullable(r.getPathInfo()).orElse("/catalog").replaceFirst("^/","");if(page.isBlank())page="catalog";
  if(!Set.of("catalog","detail","login","signup","rentals","favorites","profile","admin","new-rental","stats").contains(page)){out.sendError(404);return;}
  try{var a=actor(r);r.setAttribute("actor",a);r.setAttribute("csrf",csrf(r));r.setAttribute("page",page);r.setAttribute("data",service.page(page,a,r.getParameterMap()));
    var session=r.getSession();r.setAttribute("flash",session.getAttribute("flash"));session.removeAttribute("flash");r.setAttribute("error",session.getAttribute("error"));session.removeAttribute("error");
    r.getRequestDispatcher("/WEB-INF/views/layout.jsp").forward(r,out);
  }catch(Exception e){getServletContext().log("Page error",e);r.setAttribute("page","error");r.setAttribute("csrf",csrf(r));r.setAttribute("error",friendly(e));out.setStatus(e instanceof IllegalArgumentException?400:500);r.getRequestDispatcher("/WEB-INF/views/layout.jsp").forward(r,out);}
 }
 protected void doPost(HttpServletRequest r,HttpServletResponse out)throws IOException {
  r.setCharacterEncoding("UTF-8");String next="/catalog";
  try{if(!csrf(r).equals(r.getParameter("csrf"))){out.sendError(403,"Invalid CSRF token");return;}
   String action=CampusService.text(r.getParameterMap(),"action",40);var a=actor(r);
   switch(action){
    case "login" -> {var user=service.login(CampusService.text(r.getParameterMap(),"login_id",50),CampusService.text(r.getParameterMap(),"password",128));r.changeSessionId();r.getSession().setAttribute("uid",user.id());r.getSession().setAttribute("csrf",UUID.randomUUID().toString());}
    case "signup" -> {service.signup(r.getParameterMap());next="/login";}
    case "logout" -> r.getSession().invalidate();
    default -> {service.command(action,a,r.getParameterMap());next=switch(action){case "rent","return","review-save","review-delete" -> "/rentals";case "profile" -> "/profile";case "category-save","category-delete" -> "/admin";default -> "/catalog";};if(action.equals("deactivate"))r.getSession().invalidate();}
   }
   r.getSession().setAttribute("flash","요청을 완료했습니다.");
  }catch(Exception e){getServletContext().log("Action error",e);r.getSession().setAttribute("error",friendly(e));String a=r.getParameter("action");next="login".equals(a)?"/login":"signup".equals(a)?"/signup":"rent".equals(a)?"/new-rental":"return".equals(a)||"review-save".equals(a)?"/rentals":"profile".equals(a)?"/profile":"/catalog";}
  out.sendRedirect(r.getContextPath()+"/app"+next);
 }
 private String friendly(Exception e){if(e instanceof IllegalArgumentException||e instanceof java.time.DateTimeException)return e.getMessage();if(e instanceof SQLException)return "중복된 값이 있거나 연결된 이력 때문에 처리할 수 없습니다. 입력과 현재 상태를 확인해 주세요.";return "처리 중 오류가 발생했습니다. 서버 로그를 확인해 주세요.";}
}
