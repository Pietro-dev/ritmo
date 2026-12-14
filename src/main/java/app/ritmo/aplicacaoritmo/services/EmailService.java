package app.ritmo.aplicacaoritmo.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "envio-email");
        thread.setDaemon(true);
        return thread;
    });

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${app.email.from:}")
    private String remetente;

    public void enviar(String destinatario, String assunto, String corpo) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || remetente == null || remetente.isBlank()) {
            throw new IllegalStateException(
                    "Configure SMTP_HOST, SMTP_USERNAME, SMTP_PASSWORD e SMTP_FROM para enviar e-mails."
            );
        }
        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(destinatario);
        mensagem.setSubject(assunto);
        mensagem.setText(corpo);
        // Envio fora da requisição: o handshake SMTP leva alguns segundos e não deve travar o usuário.
        EXECUTOR.execute(() -> {
            try {
                mailSender.send(mensagem);
            } catch (RuntimeException ex) {
                log.error("Falha ao enviar e-mail com o assunto '{}': {}", assunto, ex.getMessage());
            }
        });
    }
}
