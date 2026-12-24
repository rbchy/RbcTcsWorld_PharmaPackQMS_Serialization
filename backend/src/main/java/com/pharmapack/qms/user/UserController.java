package com.pharmapack.qms.user;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** For administrators only; the service checks the role. */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService service;

    public UserController(UserService service) { this.service = service; }

    @GetMapping
    public List<UserResponse> list() { return service.list(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@RequestBody UserService.Create x) { return service.create(x); }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @RequestBody UserService.Update x) { return service.update(id, x); }

    @PatchMapping("/{id}/status")
    public UserResponse status(@PathVariable Long id, @RequestBody UserService.Status x) { return service.status(id, x); }

    @PostMapping("/{id}/unlock")
    public UserResponse unlock(@PathVariable Long id) { return service.unlock(id); }

    @PostMapping("/{id}/reset-password")
    public UserResponse resetPassword(@PathVariable Long id, @RequestBody UserService.Reset x) { return service.resetPassword(id, x); }
}
