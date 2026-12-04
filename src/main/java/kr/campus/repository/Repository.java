package kr.campus.repository;
import java.sql.*;
import java.util.*;

/** SQL access only. The service owns connection and transaction lifetime. */
public final class Repository {
    public static List<Map<String,Object>> list(Connection c,String sql,Object... args)throws SQLException {
        try(var p=c.prepareStatement(sql)){bind(p,args);try(var r=p.executeQuery()){
            var rows=new ArrayList<Map<String,Object>>();var m=r.getMetaData();
            while(r.next()){var row=new LinkedHashMap<String,Object>();for(int i=1;i<=m.getColumnCount();i++)row.put(m.getColumnLabel(i).toLowerCase(Locale.ROOT),r.getObject(i));rows.add(row);}return rows;
        }}
    }
    public static Map<String,Object> one(Connection c,String sql,Object... args)throws SQLException {var rows=list(c,sql,args);return rows.isEmpty()?null:rows.get(0);}
    public static long insert(Connection c,String sql,Object... args)throws SQLException {
        try(var p=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){bind(p,args);p.executeUpdate();try(var r=p.getGeneratedKeys()){r.next();return r.getLong(1);}}
    }
    public static int update(Connection c,String sql,Object... args)throws SQLException {try(var p=c.prepareStatement(sql)){bind(p,args);return p.executeUpdate();}}
    private static void bind(PreparedStatement p,Object[] args)throws SQLException {for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);}
}
