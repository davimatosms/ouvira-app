package app.ouvira.api.service;

import app.ouvira.api.dto.QueueResponse;
import app.ouvira.api.model.Job;
import app.ouvira.api.model.Meeting;
import app.ouvira.api.repository.JobQueueRepository;
import org.springframework.stereotype.Service;

/** Posição na fila e previsão. O controle da cota da Groq entra na etapa 7. */
@Service
public class QueueService {

    private final JobQueueRepository jobs;

    public QueueService(JobQueueRepository jobs) {
        this.jobs = jobs;
    }

    public QueueResponse info(Meeting meeting, Job job) {
        long position = jobs.countAhead(job.getId()) + 1;
        return new QueueResponse(meeting.getId(), meeting.getStatus(), position, etaText(position));
    }

    static String etaText(long position) {
        return position <= 3 ? "em alguns minutos" : "hoje à tarde";
    }
}
