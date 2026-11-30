package app.ouvira.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Envio real por SMTP (Oracle Email Delivery). Ativo só com {@code spring.mail.host}. */
@Component
@ConditionalOnExpression("!'${spring.mail.host:}'.isEmpty()")
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final String from;

    public SmtpEmailSender(JavaMailSender mailSender,
                           @Value("${ouvira.mail.from:Ouvira <nao-responda@ouvira.app>}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void sendWaitlistConfirmation(String to, String confirmUrl) {
        send(to, "Confirme seu e-mail na lista de espera da Ouvira",
                "Olá!\n\nPara confirmar sua vaga na lista de espera da Ouvira, abra o link:\n"
                        + confirmUrl + "\n\nSe você não pediu isso, é só ignorar este e-mail.\n\nEquipe Ouvira");
    }

    @Override
    public void sendLoginCode(String to, String code) {
        send(to, "Seu código de acesso à Ouvira: " + code,
                "Seu código para entrar na Ouvira é:\n\n    " + code
                        + "\n\nEle vale por 10 minutos e só pode ser usado uma vez."
                        + "\nSe você não tentou entrar, ignore este e-mail.\n\nEquipe Ouvira");
    }

    @Override
    public void sendMeetingReady(String to, String title, String link) {
        send(to, "Sua reunião está pronta: " + title,
                "Olá!\n\nA transcrição e o resumo da reunião \"" + title + "\" ficaram prontos.\n\nAbra aqui:\n"
                        + link + "\n\nPara não receber mais estes avisos, desligue as notificações por e-mail no seu perfil."
                        + "\n\nEquipe Ouvira");
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage m = new SimpleMailMessage();
        m.setFrom(from);
        m.setTo(to);
        m.setSubject(subject);
        m.setText(text);
        mailSender.send(m);
    }
}
