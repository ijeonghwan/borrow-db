package kr.campus.repository;

import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class Database {
    private final String url,user,password;
    public Database(String url,String user,String password){this.url=url;this.user=user;this.password=password;}
    public static Database environment(){return new Database(System.getenv().getOrDefault("DB_URL","jdbc:h2:file:./data/borrow;MODE=MySQL;DATABASE_TO_LOWER=TRUE"),System.getenv().getOrDefault("DB_USER","sa"),System.getenv().getOrDefault("DB_PASSWORD",""));}
    public Connection open() throws SQLException {var c=DriverManager.getConnection(url,user,password);c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);return c;}
    public void initialize() throws Exception {
        if(!url.startsWith("jdbc:h2:") && !"true".equals(System.getenv("INIT_DB"))) return;
        try(var c=open()) {
            script(c,"schema.sql");
            if(((Number)Repository.one(c,"SELECT COUNT(*) n FROM members").get("n")).longValue()==0) script(c,"seed.sql");
        }
    }
    private void script(Connection c,String file) throws Exception {
        try(var in=Objects.requireNonNull(getClass().getResourceAsStream("/"+file))) {
            for(String sql:new String(in.readAllBytes(),StandardCharsets.UTF_8).split(";"))
                if(!sql.isBlank()) try(var s=c.createStatement()){s.execute(sql);}
        }
    }
    public interface Work<T>{T run(Connection c)throws Exception;}
    public <T>T tx(Work<T> work)throws Exception {
        try(var c=open()){c.setAutoCommit(false);try {T result=work.run(c);c.commit();return result;}catch(Exception e){c.rollback();throw e;}}
    }
}
