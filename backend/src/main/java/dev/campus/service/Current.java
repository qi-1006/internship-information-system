package dev.campus.service;

import jakarta.servlet.http.HttpServletRequest;
import dev.campus.entity.User;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

@Service @RequiredArgsConstructor
public class Current {
    private final HttpServletRequest request;
    private final Accounts accounts;

    public User user(){return accounts.authenticate(request.getHeader("Authorization"),false);}
    public User require(String role){
        User u=user();
        Rules.allow(role.equals(u.role));
        return u;
    }
    public User publisher(){
        User u=user();
        Rules.allow("ADMIN".equals(u.role)||"ENTERPRISE".equals(u.role));
        return u;
    }
}
