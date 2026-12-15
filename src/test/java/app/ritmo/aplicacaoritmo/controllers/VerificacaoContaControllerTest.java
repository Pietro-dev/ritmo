package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.services.CadastroService;
import app.ritmo.aplicacaoritmo.services.VerificacaoContaService;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class VerificacaoContaControllerTest {
    private final CadastroService cadastroService = mock(CadastroService.class);
    private final VerificacaoContaController controller = new VerificacaoContaController(
            mock(VerificacaoContaService.class), cadastroService
    );

    @Test
    void exibeMensagemGenericaAoSolicitarReenvio() {
        var model = new ExtendedModelMap();

        assertEquals("reenviar-confirmacao", controller.reenviarConfirmacao("usuario@example.com", model));

        verify(cadastroService).reenviarConfirmacaoEmail("usuario@example.com");
        assertEquals(true, model.getAttribute("solicitacaoRecebida"));
    }

    @Test
    void naoRevelaContaMesmoQuandoEnvioFalha() {
        doThrow(new IllegalStateException("SMTP indisponível")).when(cadastroService)
                .reenviarConfirmacaoEmail("usuario@example.com");
        var model = new ExtendedModelMap();

        assertEquals("reenviar-confirmacao", controller.reenviarConfirmacao("usuario@example.com", model));

        assertEquals(true, model.getAttribute("solicitacaoRecebida"));
    }
}
