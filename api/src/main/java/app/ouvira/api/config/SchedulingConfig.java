package app.ouvira.api.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga o {@code @Scheduled} do worker da fila. */
@Configuration
@EnableScheduling
public class SchedulingConfig {}
