package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class EmailService {
    private final RestClient brevo;
    private final String apiKey;
    private final String remetente;
    private final String nomeRemetente;

    public EmailService(@Qualifier("brevoRestClient") RestClient brevo,
                        @Value("${integrations.brevo.api-key:}") String apiKey,
                        @Value("${app.email.from:}") String remetente,
                        @Value("${app.email.from-name:Ritmo}") String nomeRemetente) {
        this.brevo = brevo;
        this.apiKey = apiKey;
        this.remetente = remetente;
        this.nomeRemetente = nomeRemetente;
    }

    public void enviar(String destinatario, String assunto, String corpo) {
        if (apiKey.isBlank() || remetente.isBlank()) {
            log.error("Configure BREVO_API_KEY e BREVO_FROM para enviar e-mails.");
            throw new EnvioEmailException();
        }

        var mensagem = Map.of(
                "sender", Map.of("email", remetente, "name", nomeRemetente),
                "to", List.of(Map.of("email", destinatario)),
                "subject", assunto,
                "textContent", corpo
        );
        try {
            var resposta = brevo.post()
                    .uri("/v3/smtp/email")
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(mensagem)
                    .retrieve()
                    .toBodilessEntity();
            if (!resposta.getStatusCode().is2xxSuccessful()) {
                log.error("Brevo não aceitou o envio de e-mail (HTTP {}).", resposta.getStatusCode().value());
                throw new EnvioEmailException();
            }
        } catch (RestClientResponseException ex) {
            log.error("Brevo recusou o envio de e-mail (HTTP {}).", ex.getStatusCode().value());
            throw new EnvioEmailException();
        } catch (RestClientException ex) {
            log.error("Falha de comunicação com a API do Brevo ({}).", ex.getClass().getSimpleName());
            throw new EnvioEmailException();
        }
    }
}
