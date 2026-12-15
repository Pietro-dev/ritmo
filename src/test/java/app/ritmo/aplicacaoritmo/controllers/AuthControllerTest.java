package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.dto.TriagemEtariaDTO;
import app.ritmo.aplicacaoritmo.dto.UsuarioInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.exceptions.EnvioEmailException;
import app.ritmo.aplicacaoritmo.services.CadastroParentalTokenService;
import app.ritmo.aplicacaoritmo.services.CadastroService;
import app.ritmo.aplicacaoritmo.services.FraseMotivacionalService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {
    private static final Instant AGORA = Instant.parse("2026-01-01T12:00:00Z");
    private final CadastroService cadastroService = mock(CadastroService.class);
    private final AuthController controller = new AuthController(cadastroService, mock(FraseMotivacionalService.class),
            Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void triagemDistingueMenoresDeDozeAnos() {
        assertTriagem(LocalDate.now().minusYears(12).plusDays(1), true);
        assertTriagem(LocalDate.now().minusYears(12), false);
        assertTriagem(LocalDate.now().minusYears(20), false);
    }

    @Test
    void solicitacaoMantemBloqueioAteAutorizacao() {
        UsuarioInputDTO dto = dto("responsavel@example.com");
        UUID jti = UUID.randomUUID();
        when(cadastroService.iniciarCadastroParental(dto)).thenReturn(
                new CadastroParentalTokenService.TokenEmitido("token", jti, AGORA.plus(Duration.ofMinutes(30))));
        MockHttpServletRequest request = requestMenor();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.setSecure(true);

        assertEquals("redirect:/cadastro/dados", controller.cadastrar(dto,
                new BeanPropertyBindingResult(dto, "usuarioInputDTO"), request, response, new ExtendedModelMap()));
        String header = response.getHeader("Set-Cookie");
        assertTrue(header.contains("Max-Age=1800"));
        assertTrue(header.contains("Secure"));
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Lax"));
        String valor = "p." + jti + "." + AGORA.plus(Duration.ofMinutes(30)).getEpochSecond();
        request.setCookies(new Cookie("cadastro_menor", valor));

        assertEquals("redirect:/cadastro/dados",
                controller.exibirTriagem(new ExtendedModelMap(), request, new MockHttpServletResponse()));
        assertEquals("cadastro-aguardando",
                controller.exibirDadosCadastro(new ExtendedModelMap(), request, new MockHttpServletResponse()));
        assertEquals("redirect:/cadastro/dados", controller.cadastrar(dto,
                new BeanPropertyBindingResult(dto, "usuarioInputDTO"), request, new MockHttpServletResponse(),
                new ExtendedModelMap()));
        verify(cadastroService).iniciarCadastroParental(dto);

        when(cadastroService.autorizacaoParentalConcluida(jti)).thenReturn(true);
        MockHttpServletResponse depois = new MockHttpServletResponse();
        assertEquals("redirect:/login?verificacaoEnviada",
                controller.exibirDadosCadastro(new ExtendedModelMap(), request, depois));
        assertTrue(depois.getHeader("Set-Cookie").contains("Max-Age=0"));
        assertNull(request.getSession().getAttribute(AuthController.MENOR_IDENTIFICADO));
    }

    @Test
    void prazoExpiradoLiberaNovaTriagemMesmoComCookieOuSessaoAntiga() {
        MockHttpServletRequest request = requestMenor();
        request.setCookies(new Cookie("cadastro_menor", "p." + UUID.randomUUID() + "." + AGORA.getEpochSecond()));
        assertEquals("cadastro", controller.exibirTriagem(new ExtendedModelMap(), request, new MockHttpServletResponse()));
        assertNull(request.getSession().getAttribute(AuthController.MENOR_IDENTIFICADO));

        request = requestMenor();
        request.setCookies();
        assertEquals("cadastro", controller.exibirTriagem(new ExtendedModelMap(), request, new MockHttpServletResponse()));
        assertNull(request.getSession().getAttribute("CADASTRO_INICIADO"));
    }

    @Test
    void erroDeCadastroMantemTriagemEExibeMensagem() {
        UsuarioInputDTO dto = dto("ESTUDANTE@example.com");
        MockHttpServletRequest request = requestMenor();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var result = new BeanPropertyBindingResult(dto, "usuarioInputDTO");
        doThrow(new NegocioException("E-mails devem ser diferentes.")).when(cadastroService).iniciarCadastroParental(dto);

        assertEquals("cadastro-dados", controller.cadastrar(dto, result, request, response, new ExtendedModelMap()));
        assertEquals("E-mails devem ser diferentes.", result.getGlobalError().getDefaultMessage());
        assertEquals(true, request.getSession().getAttribute(AuthController.MENOR_IDENTIFICADO));
        assertNull(response.getHeader("Set-Cookie"));
    }

    @Test
    void falhaDeEnvioPermiteTentarCadastroNovamente() {
        UsuarioInputDTO dto = dto("responsavel@example.com");
        MockHttpServletRequest request = requestMenor();
        var result = new BeanPropertyBindingResult(dto, "usuarioInputDTO");
        doThrow(new EnvioEmailException()).when(cadastroService).iniciarCadastroParental(dto);

        assertEquals("cadastro-dados", controller.cadastrar(dto, result, request,
                new MockHttpServletResponse(), new ExtendedModelMap()));
        assertEquals("Não foi possível enviar o e-mail. Tente novamente mais tarde.",
                result.getGlobalError().getDefaultMessage());
    }

    private void assertTriagem(LocalDate nascimento, boolean menor) {
        var dto = new TriagemEtariaDTO(nascimento);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        assertEquals("redirect:/cadastro/dados", controller.processarTriagem(dto,
                new BeanPropertyBindingResult(dto, "triagemEtariaDTO"), request, response, new ExtendedModelMap()));
        assertEquals(menor ? Boolean.TRUE : null, request.getSession().getAttribute(AuthController.MENOR_IDENTIFICADO));
        if (menor) {
            assertTrue(response.getHeader("Set-Cookie").contains("Max-Age=1800"));
            request.setCookies(new Cookie("cadastro_menor", "1"));
        }
        var model = new ExtendedModelMap();
        assertEquals("cadastro-dados", controller.exibirDadosCadastro(model, request, new MockHttpServletResponse()));
        assertEquals(menor, model.getAttribute("menorIdentificado"));
    }

    private UsuarioInputDTO dto(String responsavel) {
        return new UsuarioInputDTO("Estudante", "estudante@example.com", "Senha123!", responsavel, false);
    }

    private MockHttpServletRequest requestMenor() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("CADASTRO_INICIADO", true);
        session.setAttribute(AuthController.MENOR_IDENTIFICADO, true);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        request.setCookies(new Cookie("cadastro_menor", "1"));
        return request;
    }
}
