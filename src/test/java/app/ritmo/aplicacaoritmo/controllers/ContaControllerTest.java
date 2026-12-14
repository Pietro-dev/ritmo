package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.PerfilInputDTO;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.services.ContaService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContaControllerTest {
    @Test
    void mantemErroDeSenhaFracaNoFormulario() {
        var service = mock(ContaService.class);
        var securityUtils = mock(SecurityUtils.class);
        var usuario = new Usuario();
        usuario.setRole(Role.ROLE_ESTUDANTE);
        when(securityUtils.getUsuarioLogado()).thenReturn(usuario);
        var controller = new ContaController(service, securityUtils);
        var dto = new PerfilInputDTO("Estudante", "SenhaAntiga1!", "fraca", "fraca");
        var result = new BeanPropertyBindingResult(dto, "perfilInput");

        try (var factory = Validation.buildDefaultValidatorFactory()) {
            new SpringValidatorAdapter(factory.getValidator()).validate(dto, result);
        }

        assertEquals("conta/perfil", controller.atualizarPerfil(dto, result, new ExtendedModelMap()));
        assertNotNull(result.getFieldError("novaSenha"));
        verify(service, never()).atualizarPerfil(dto);
    }
}
