package app.ouvira.api.repository;

import app.ouvira.api.model.EmailSuppression;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailSuppressionRepository extends JpaRepository<EmailSuppression, String> {
}
