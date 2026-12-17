package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CadastroParentalTokenServiceTest {
    private static final Instant AGORA = Instant.parse("2026-01-01T12:00:00Z");

    @Test
    void tokenExpiraExatamenteAposTrintaMinutos() {
        CadastroParentalTokenService emissor = service(AGORA);
        var dto = new UsuarioInputDTO("Estudante", "estudante@example.com", "Senha123!",
                "responsavel@example.com", false);
        var token = emissor.emitir(dto, "senha-hash");

        assertEquals(AGORA.plus(Duration.ofMinutes(30)), token.expiraEm());
        var dados = service(token.expiraEm().minusSeconds(1)).validar(token.valor());
        assertEquals(token.jti(), dados.jti());
        assertEquals(dto.email(), dados.email());
        assertThrows(IllegalArgumentException.class, () -> service(token.expiraEm()).validar(token.valor()));
    }

    private CadastroParentalTokenService service(Instant instante) {
        var service = new CadastroParentalTokenService(new ObjectMapper(), Clock.fixed(instante, ZoneOffset.UTC));
        ReflectionTestUtils.setField(service, "chaveConfigurada", "chave-teste");
        return service;
    }
}
