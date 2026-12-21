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
public class ManagementController {
    private final Current current;
    private final Management service;
    private final Jobs jobs;
    private User admin(){return current.require("ADMIN");}

    @GetMapping("/admin/dashboard")
    Object dashboard(){admin();return service.dashboard();}
    @GetMapping("/admin/users")
    Object users(){admin();return service.users();}
    @GetMapping("/admin/enterprises")
    Object companies(){admin();return service.companies();}
    @PatchMapping("/admin/users/{id}/status")
    void status(@PathVariable Long id,@RequestBody Map<String,String> data){service.status(admin(),id,data.get("status"));}
    @GetMapping("/admin/logs")
    Object logs(){admin();return service.logs();}
    @GetMapping("/enterprises/{id}")
    Company company(@PathVariable Long id){return service.publicCompany(id);}
    @GetMapping("/enterprise/profile")
    Company profile(){return jobs.own(current.require("ENTERPRISE"));}
    @PutMapping("/enterprise/profile")
    void edit(@RequestBody Company data){service.profile(profile(),data);}
    @GetMapping("/categories")
    Object categories(){return service.categories(false);}
    @GetMapping("/admin/categories")
    Object all(){admin();return service.categories(true);}
    @PostMapping("/admin/categories")
    void add(@RequestBody Category data){admin();service.save(null,data);}
    @PutMapping("/admin/categories/{id}")
    void edit(@PathVariable Long id,@RequestBody Category data){admin();service.save(id,data);}
    @DeleteMapping("/admin/categories/{id}")
    void remove(@PathVariable Long id){admin();service.remove(id);}
}
