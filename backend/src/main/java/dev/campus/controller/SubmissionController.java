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
public class SubmissionController {
    private final Current current;
    private final Submissions service;
    private User student(){return current.require("STUDENT");}

    @GetMapping("/favorites")
    Object favorites(){return service.favorites(student());}
    @PutMapping("/favorites/{id}")
    void add(@PathVariable Long id){service.favorite(student(),id,true);}
    @DeleteMapping("/favorites/{id}")
    void remove(@PathVariable Long id){service.favorite(student(),id,false);}
    @PostMapping("/applications")
    void apply(@RequestBody Submissions.Apply data){service.submit(student(),data);}
    @GetMapping("/applications")
    Object mine(){return service.list(student());}
    @PatchMapping("/applications/{id}/withdraw")
    void withdraw(@PathVariable Long id,@RequestBody Submissions.Update data){service.decide(student(),id,data);}
    @GetMapping("/enterprise/applications")
    Object inbox(){return service.list(current.require("ENTERPRISE"));}
    @PatchMapping("/enterprise/applications/{id}")
    void decide(@PathVariable Long id,@RequestBody Submissions.Update data){service.decide(current.require("ENTERPRISE"),id,data);}
}
