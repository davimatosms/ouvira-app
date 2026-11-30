package app.ouvira.api.service;

import app.ouvira.api.dto.TaskRequest;
import app.ouvira.api.dto.TaskResponse;
import app.ouvira.api.exception.NotFoundException;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.model.Task;
import app.ouvira.api.repository.MeetingRepository;
import app.ouvira.api.repository.TaskRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private final TaskRepository tasks;
    private final MeetingRepository meetings;

    public TaskService(TaskRepository tasks, MeetingRepository meetings) {
        this.tasks = tasks;
        this.meetings = meetings;
    }

    @Transactional
    public TaskResponse create(long userId, long meetingId, TaskRequest request) {
        Meeting meeting = meetings.findByIdAndOwnerId(meetingId, userId)
                .orElseThrow(() -> new NotFoundException("Reunião não encontrada."));
        String owner = request.owner() == null || request.owner().isBlank() ? null : request.owner().trim();
        Task task = tasks.save(new Task(meetingId, owner, request.text().trim(), request.due(), null));
        return toResponse(task, meeting.getTitle());
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(long userId, Boolean done) {
        List<Task> found = done == null ? tasks.findAllByOwner(userId) : tasks.findAllByOwnerAndDone(userId, done);
        Set<Long> ids = found.stream().map(Task::getMeetingId).collect(Collectors.toSet());
        Map<Long, String> titles = new HashMap<>();
        meetings.findAllById(ids).forEach(m -> titles.put(m.getId(), m.getTitle()));
        return found.stream().map(t -> toResponse(t, titles.get(t.getMeetingId()))).toList();
    }

    @Transactional
    public TaskResponse setDone(long userId, long taskId, boolean done) {
        Task task = tasks.findByIdAndOwner(taskId, userId)
                .orElseThrow(() -> new NotFoundException("Tarefa não encontrada."));
        task.setDone(done);
        String title = meetings.findById(task.getMeetingId()).map(Meeting::getTitle).orElse(null);
        return toResponse(task, title);
    }

    static TaskResponse toResponse(Task t, String meetingTitle) {
        Integer startSec = t.getStartMs() == null ? null : t.getStartMs() / 1000;
        return new TaskResponse(t.getId(), t.getMeetingId(), meetingTitle, t.getDescription(),
                t.getAssignee(), t.getDueDate(), t.isDone(), startSec);
    }
}
