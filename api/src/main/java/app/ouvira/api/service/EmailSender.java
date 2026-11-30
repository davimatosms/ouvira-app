package app.ouvira.api.service;

public interface EmailSender {
    void sendWaitlistConfirmation(String to, String confirmUrl);

    void sendLoginCode(String to, String code);

    void sendMeetingReady(String to, String title, String link);
}
