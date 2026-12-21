package dev.campus.controller;

import dev.campus.service.*;
import dev.campus.entity.*;
import static dev.campus.service.Rules.*;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AccountController {
    private final Accounts accounts;
    private final Current current;

    @PostMapping("/auth/register")
    User register(@RequestBody Accounts.Credentials data){return accounts.create(data,"STUDENT");}

    @PostMapping("/auth/login")
    Object login(@RequestBody Accounts.Credentials data) throws Exception{return accounts.login(data);}

    @PostMapping("/auth/logout")
    void logout(@RequestHeader("Authorization") String header){accounts.authenticate(header,true);}

    @GetMapping("/users/me")
    User me(){return current.user();}

    @PutMapping("/users/me")
    void edit(@RequestBody Accounts.Profile data){accounts.edit(me(),data);}

    @PutMapping("/users/me/password")
    void password(@RequestBody Accounts.Password data){accounts.changePassword(me(),data);}

    @PostMapping("/admin/enterprises")
    User enterprise(@RequestBody Accounts.Credentials data){
        current.require("ADMIN");
        return accounts.create(data,"ENTERPRISE");
    }
}
