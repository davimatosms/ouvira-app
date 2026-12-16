package app.ouvira.api.controller;

import app.ouvira.api.config.security.AuthUser;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.dto.TaskUpdateRequest;
import app.ouvira.api.service.TaskService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService tasks;
    private final app.ouvira.api.service.PublicIds ids;

    public TaskController(TaskService tasks, app.ouvira.api.service.PublicIds ids) {
        this.ids = ids;
        this.tasks = tasks;
    }

    @GetMapping
    public List<TaskResponse> list(@AuthenticationPrincipal AuthUser user,
                                   @RequestParam(value = "done", required = false) Boolean done) {
        return tasks.list(user.id(), done);
    }

    @PatchMapping("/{id}")
    public TaskResponse update(@AuthenticationPrincipal AuthUser user, @PathVariable("id") String rawId,
                               @Valid @RequestBody TaskUpdateRequest request) {
        return tasks.setDone(user.id(), ids.task(rawId), request.done());
    }
}
