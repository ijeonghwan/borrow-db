package kr.campus;
import org.apache.catalina.startup.Tomcat;
import java.nio.file.*;
import java.util.TimeZone;
public final class Main {
 public static void main(String[] args)throws Exception {
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
    var tomcat=new Tomcat();tomcat.setBaseDir(".tomcat");tomcat.setPort(Integer.parseInt(System.getenv().getOrDefault("PORT","8080")));
    tomcat.getConnector().setProperty("address","127.0.0.1");
    var ctx=tomcat.addWebapp("",Path.of("src/main/webapp").toAbsolutePath().toString());
    ctx.setParentClassLoader(Main.class.getClassLoader());
    tomcat.start();System.out.println("빌려쓰다: http://localhost:"+tomcat.getConnector().getPort()+"/app/catalog");tomcat.getServer().await();
 }
}
