package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.PeriodoDashboard;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import app.ritmo.aplicacaoritmo.services.DashboardService;
import app.ritmo.aplicacaoritmo.services.FraseMotivacionalService;
import app.ritmo.aplicacaoritmo.services.PainelAdminService;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DashboardControllerTest {
    private final FraseMotivacionalService frases = mock(FraseMotivacionalService.class);
    private final SecurityUtils securityUtils = mock(SecurityUtils.class);
    private final DashboardService dashboardService = mock(DashboardService.class);
    private final PainelAdminService painelAdminService = mock(PainelAdminService.class);
    private final AuditoriaService auditoriaService = mock(AuditoriaService.class);
    private final DashboardController controller = new DashboardController(
            frases, securityUtils, dashboardService, painelAdminService, auditoriaService
    );

    @Test
    void registraCadaAcessoDoEstudante() {
        Usuario usuario = usuario(Role.ROLE_ESTUDANTE);
        var model = new ExtendedModelMap();

        assertEquals("dashboard", controller.dashboard(PeriodoDashboard.TRINTA_DIAS, model));
        assertEquals("dashboard", controller.dashboard(PeriodoDashboard.SETE_DIAS, new ExtendedModelMap()));

        assertEquals(usuario, model.getAttribute("usuario"));
        assertFalse((Boolean) model.getAttribute("ehAdmin"));
        verify(auditoriaService, times(2)).registrar(
                usuario.getEmail(), AcaoAuditoria.ACESSAR_DASHBOARD, "Usuário acessou o dashboard."
        );
        verify(painelAdminService, never()).carregar(PeriodoDashboard.TRINTA_DIAS);
    }

    @Test
    void registraAcessoDoAdministrador() {
        Usuario usuario = usuario(Role.ROLE_ADMIN);
        var model = new ExtendedModelMap();

        assertEquals("dashboard", controller.dashboard(PeriodoDashboard.TRINTA_DIAS, model));

        assertTrue((Boolean) model.getAttribute("ehAdmin"));
        verify(painelAdminService).carregar(PeriodoDashboard.TRINTA_DIAS);
        verify(auditoriaService).registrar(
                usuario.getEmail(), AcaoAuditoria.ACESSAR_DASHBOARD, "Usuário acessou o dashboard."
        );
    }

    private Usuario usuario(Role role) {
        Usuario usuario = new Usuario();
        usuario.setEmail("usuario@example.test");
        usuario.setRole(role);
        when(securityUtils.getUsuarioLogado()).thenReturn(usuario);
        when(frases.buscarFraseETraduzir()).thenReturn(Optional.empty());
        return usuario;
    }
}
