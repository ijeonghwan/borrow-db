package kr.campus.domain;
public record Actor(long id,String name,String role) {
    public long getId(){return id;} public String getName(){return name;} public boolean isAdmin(){return "ADMIN".equals(role);}
}
