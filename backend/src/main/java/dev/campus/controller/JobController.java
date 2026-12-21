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
public class JobController {
    private final Jobs jobs;
    private final Current current;

    @GetMapping("/jobs")
    Object list(Jobs.Filter filter){return jobs.list(null,filter);}
    @GetMapping("/jobs/{id}")
    Job detail(@PathVariable Long id){return jobs.detail(id);}

    private User actor(String scope){return current.require(scope.toUpperCase(Locale.ROOT));}

    @GetMapping("/{scope:admin|enterprise}/jobs")
    Object manage(@PathVariable String scope,Jobs.Filter filter){return jobs.list(actor(scope),filter);}
    @PostMapping("/{scope:admin|enterprise}/jobs")
    Job create(@PathVariable String scope,@RequestBody Job job){return jobs.save(actor(scope),null,job);}
    @PutMapping("/{scope:admin|enterprise}/jobs/{id}")
    Job edit(@PathVariable String scope,@PathVariable Long id,@RequestBody Job job){return jobs.save(actor(scope),id,job);}
    @PostMapping("/{scope:admin|enterprise}/jobs/{id}/{action:approve|reject|submit|offline}")
    void change(@PathVariable String scope,@PathVariable Long id,@PathVariable String action,@RequestBody Jobs.Decision data){
        jobs.change(actor(scope),id,action,data);
    }
    @DeleteMapping("/{scope:admin|enterprise}/jobs/{id}")
    void delete(@PathVariable String scope,@PathVariable Long id,@RequestParam Integer version){
        jobs.change(actor(scope),id,"delete",new Jobs.Decision(version,null));
    }
}
