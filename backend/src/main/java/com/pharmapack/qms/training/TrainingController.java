package com.pharmapack.qms.training;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/training")
public class TrainingController {

    private final TrainingService service;

    public TrainingController(TrainingService service) { this.service = service; }

    @GetMapping("/courses")
    public List<TrainingCourse> courses() { return service.courses(); }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingCourse addCourse(@RequestBody TrainingService.NewCourse x) { return service.addCourse(x); }

    @PatchMapping("/courses/{id}/status")
    public TrainingCourse changeCourse(@PathVariable Long id, @RequestBody TrainingService.CourseStatus x) { return service.changeCourse(id, x); }

    @GetMapping("/matrix")
    public TrainingService.Matrix matrix() { return service.matrix(); }

    @GetMapping("/records")
    public List<TrainingService.History> history() { return service.history(); }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingService.SessionResponse train(@RequestBody TrainingService.Train x) { return service.train(x); }
}
