package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;

class EmailServiceTest {
    private MockRestServiceServer server;
    private EmailService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.brevo.com");
        server = MockRestServiceServer.bindTo(builder).build();
        service = new EmailService(builder.build(), "chave-teste", "remetente@example.com", "Ritmo");
    }

    @Test
    void enviaMensagemPelaApiTransacional() {
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "chave-teste"))
                .andExpect(content().json("""
                        {"sender":{"email":"remetente@example.com","name":"Ritmo"},
                         "to":[{"email":"destinatario@example.com"}],
                         "subject":"Assunto","textContent":"Mensagem"}
                        """))
                .andRespond(withStatus(HttpStatus.CREATED));

        service.enviar("destinatario@example.com", "Assunto", "Mensagem");

        server.verify();
    }

    @Test
    void sinalizaRecusaDoProvedor() {
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(EnvioEmailException.class,
                () -> service.enviar("destinatario@example.com", "Assunto", "Mensagem"));
        server.verify();
    }

    @Test
    void sinalizaFalhaDeComunicacao() {
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withException(new IOException("conexão indisponível")));

        assertThrows(EnvioEmailException.class,
                () -> service.enviar("destinatario@example.com", "Assunto", "Mensagem"));
        server.verify();
    }

    @Test
    void naoConsideraRedirecionamentoComoEnvioAceito() {
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withStatus(HttpStatus.FOUND));

        assertThrows(EnvioEmailException.class,
                () -> service.enviar("destinatario@example.com", "Assunto", "Mensagem"));
        server.verify();
    }

    @Test
    void exigeConfiguracaoAntesDoEnvio() {
        var semChave = new EmailService(RestClient.create(), "", "remetente@example.com", "Ritmo");
        var semRemetente = new EmailService(RestClient.create(), "chave", "", "Ritmo");
        assertThrows(EnvioEmailException.class,
                () -> semChave.enviar("destinatario@example.com", "Assunto", "Mensagem"));
        assertThrows(EnvioEmailException.class,
                () -> semRemetente.enviar("destinatario@example.com", "Assunto", "Mensagem"));
    }
}
