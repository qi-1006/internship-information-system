package dev.campus.service;

import dev.campus.entity.*;
import dev.campus.mapper.*;
import static dev.campus.service.Rules.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.*;
import java.time.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nimbusds.jwt.*;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.nio.charset.StandardCharsets;

@Service @RequiredArgsConstructor
public class Accounts {
    private final UserMapper users;
    private final CompanyMapper companies;
    private final Audit audit;
    private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
    private final Map<String,Session> sessions=new java.util.concurrent.ConcurrentHashMap<>();
    private record Session(Long user,long until){}
    @Value("${campus.secret:#{T(java.util.UUID).randomUUID().toString()}}")
    private String secret;

    public record Credentials(String username,String password,String realName,String companyName){}
    public record Profile(String realName,String phone,String avatar){}
    public record Password(String oldPassword,String newPassword){}

    private String hash(String password) {
        check(password!=null&&password.length()>=8&&password.getBytes(StandardCharsets.UTF_8).length<=72,"密码至少 8 位，最多 72 字节");
        return encoder.encode(password);
    }

    @Transactional
    public User create(Credentials data,String role) {
        check(present(data.username)&&data.username.matches("[a-zA-Z0-9_.-]{3,48}"),"账号需为 3–48 位字母、数字或 ._-");
        User u=new User();
        u.username=data.username;
        u.realName=present(data.realName)?data.realName:data.username;
        u.passwordHash=hash(data.password);
        u.role=role;
        users.insert(u);
        if(role.equals("ENTERPRISE")){
            check(present(data.companyName),"请填写企业名称");
            Company company=new Company();
            company.userId=u.id;
            company.companyName=data.companyName;
            companies.insert(company);
        }
        return u;
    }

    public Map<String,Object> login(Credentials data) throws JOSEException {
        User user=users.selectOne(new QueryWrapper<User>().eq("username",data.username));
        if(user==null||data.password==null||!encoder.matches(data.password,user.passwordHash)||!"ENABLED".equals(user.status)) throw expired();
        Instant now=Instant.now();
        sessions.values().removeIf(t->t.until()<now.getEpochSecond());
        String id=UUID.randomUUID().toString();
        var claims=new JWTClaimsSet.Builder().subject(user.id.toString()).jwtID(id)
            .expirationTime(Date.from(now.plusSeconds(7200))).build();
        SignedJWT jwt=new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),claims);
        jwt.sign(new MACSigner(secret));
        audit.log(user.id,"LOGIN","USER",user.id,null,null);
        sessions.put(id,new Session(user.id,now.getEpochSecond()+7200));
        return Map.of("token",jwt.serialize(),"user",user);
    }

    private ResponseStatusException expired(){
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"账号密码错误、账号已禁用或登录已失效");
    }

    public User authenticate(String header,boolean logout){
        if(header==null||!header.startsWith("Bearer ")) throw expired();
        try {
            var jwt=SignedJWT.parse(header.substring(7));
            if(!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())||!jwt.verify(new MACVerifier(secret)))throw expired();
            var claims=jwt.getJWTClaimsSet();
            Session session=sessions.get(claims.getJWTID());
            Long id=session==null?null:session.user();
            if(id==null||!claims.getExpirationTime().after(new Date())||!id.toString().equals(claims.getSubject()))throw expired();
            User user=users.selectById(id);
            if(user==null||!"ENABLED".equals(user.status))throw expired();
            if(logout)sessions.remove(claims.getJWTID());
            return user;
        }catch(java.text.ParseException|JOSEException e){throw expired();}
    }

    public void revoke(Long id){ sessions.values().removeIf(s->id.equals(s.user())); }

    public void edit(User actor,Profile data){
        check(present(data.realName),"姓名不能为空");
        changed(users.update(new UpdateWrapper<User>().eq("id",actor.id).set("real_name",data.realName)
            .set("phone",data.phone).set("avatar",data.avatar)));
    }

    public void changePassword(User actor,Password data){
        check(data.oldPassword!=null&&encoder.matches(data.oldPassword,actor.passwordHash),"原密码错误");
        changed(users.update(new UpdateWrapper<User>().eq("id",actor.id).set("password_hash",hash(data.newPassword))));
        revoke(actor.id);
    }
}
