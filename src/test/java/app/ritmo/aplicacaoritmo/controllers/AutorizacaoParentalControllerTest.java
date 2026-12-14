package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.dto.AceiteParentalDTO;
import app.ritmo.aplicacaoritmo.services.CadastroParentalTokenService;
import app.ritmo.aplicacaoritmo.services.CadastroService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AutorizacaoParentalControllerTest {
    private final CadastroService service = mock(CadastroService.class);
    private final AutorizacaoParentalController controller = new AutorizacaoParentalController(service);
    private final CadastroParentalTokenService.DadosCadastro dados = new CadastroParentalTokenService.DadosCadastro(
            "Estudante", "estudante@example.com", "hash", "responsavel@example.com",
            UUID.randomUUID(), Instant.now().plusSeconds(1800).getEpochSecond());

    @Test
    void naoCriaContaSemConsentimentoExpresso() {
        var dto = new AceiteParentalDTO("token", false);
        var result = new BeanPropertyBindingResult(dto, "aceiteParentalDTO");
        result.rejectValue("consentimentoExpresso", "consentimento.obrigatorio");
        var request = new MockHttpServletRequest();
        var model = new ExtendedModelMap();
        when(service.validarTokenParental("token")).thenReturn(dados);

        assertEquals("autorizar-cadastro", controller.autorizar(dto, result, request, model));
        verify(service, never()).concluirAutorizacaoParental(dados, request);
        assertNull(model.getAttribute("autorizado"));
    }

    @Test
    void criaContaQuandoResponsavelAutoriza() {
        var dto = new AceiteParentalDTO("token", true);
        var request = new MockHttpServletRequest();
        var model = new ExtendedModelMap();
        when(service.validarTokenParental("token")).thenReturn(dados);

        assertEquals("autorizar-cadastro", controller.autorizar(dto,
                new BeanPropertyBindingResult(dto, "aceiteParentalDTO"), request, model));
        verify(service).concluirAutorizacaoParental(dados, request);
        assertEquals(true, model.getAttribute("autorizado"));
    }
}
