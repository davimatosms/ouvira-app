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
        return toResponse(task, meeting);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(long userId, Boolean done) {
        List<Task> found = done == null ? tasks.findAllByOwner(userId) : tasks.findAllByOwnerAndDone(userId, done);
        Set<Long> ids = found.stream().map(Task::getMeetingId).collect(Collectors.toSet());
        Map<Long, Meeting> byId = new HashMap<>();
        meetings.findAllById(ids).forEach(m -> byId.put(m.getId(), m));
        return found.stream().map(t -> toResponse(t, byId.get(t.getMeetingId()))).toList();
    }

    @Transactional
    public TaskResponse setDone(long userId, long taskId, boolean done) {
        Task task = tasks.findByIdAndOwner(taskId, userId)
                .orElseThrow(() -> new NotFoundException("Tarefa não encontrada."));
        task.setDone(done);
        return toResponse(task, meetings.findById(task.getMeetingId()).orElse(null));
    }

    /** {@code meeting} pode ser nulo (reunião apagada no meio): sai sem id e título da reunião. */
    static TaskResponse toResponse(Task t, Meeting meeting) {
        Integer startSec = t.getStartMs() == null ? null : t.getStartMs() / 1000;
        return new TaskResponse(t.getPublicId(), meeting == null ? null : meeting.getPublicId(),
                meeting == null ? null : meeting.getTitle(), t.getDescription(),
                t.getAssignee(), t.getDueDate(), t.isDone(), startSec);
    }
}
