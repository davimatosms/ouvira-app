package app.ouvira.api.service;

public interface EmailSender {
    void sendWaitlistConfirmation(String to, String confirmUrl);
}
