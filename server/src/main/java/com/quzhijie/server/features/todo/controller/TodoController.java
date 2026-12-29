package com.quzhijie.server.features.todo.controller;

import com.quzhijie.server.features.todo.dto.TodoSnapshot;
import com.quzhijie.server.features.todo.service.TodoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/todo")
public class TodoController {
    private final TodoService todo;

    @GetMapping("/snapshot")
    public TodoSnapshot.Response read() {
        return todo.read();
    }

    @PutMapping("/snapshot")
    public TodoSnapshot.Response save(@Valid @RequestBody TodoSnapshot.SaveRequest request,
                                      HttpServletRequest http) {
        if (!"1".equals(http.getHeader("X-Blog-Todo"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请求校验失败");
        }
        return todo.save(request);
    }
}
