package com.quzhijie.server.features.todo.controller;

import com.quzhijie.server.features.todo.dto.TodoSnapshot;
import com.quzhijie.server.features.todo.service.TodoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/todo/sync-token")
public class AdminTodoSyncController {
    private final TodoService todo;

    @GetMapping
    public TodoSnapshot.SyncStatus status() {
        return todo.syncStatus();
    }

    @PostMapping("/rotate")
    public TodoSnapshot.RotatedToken rotate() {
        return todo.rotateSyncToken();
    }

    @DeleteMapping
    public ResponseEntity<Void> revoke() {
        todo.revokeSyncToken();
        return ResponseEntity.noContent().build();
    }
}
