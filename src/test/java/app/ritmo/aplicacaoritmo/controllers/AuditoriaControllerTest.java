package app.ritmo.aplicacaoritmo.controllers;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.infra.security.RevelacaoEmailRateLimiter;
import app.ritmo.aplicacaoritmo.services.AuditoriaService;
import app.ritmo.aplicacaoritmo.services.UsuarioAdminService;
import app.ritmo.aplicacaoritmo.exceptions.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.ui.ExtendedModelMap;

import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditoriaControllerTest {
    @Test
    void permiteConsultasConsecutivasERegistraCadaUma() {
        var service = mock(AuditoriaService.class);
        var securityUtils = mock(SecurityUtils.class);
        var usuario = new Usuario();
        usuario.setEmail("admin@example.com");
        when(securityUtils.getUsuarioLogado()).thenReturn(usuario);
        when(service.pesquisar(null, null, null, PageRequest.of(0, 25))).thenReturn(Page.empty());
        var controller = new AuditoriaController(service, securityUtils, mock(RevelacaoEmailRateLimiter.class));

        for (int i = 0; i < 12; i++) {
            assertEquals("admin/auditorias",
                    controller.listar(null, null, null, 0, new ExtendedModelMap()));
        }

        verify(service, times(12)).pesquisar(null, null, null, PageRequest.of(0, 25));
        verify(service, times(12)).registrarComDetalhes(
                eq("admin@example.com"), eq(AcaoAuditoria.CONSULTAR_AUDITORIAS),
                any(), any(), eq(null), eq(null), eq(null));
    }

    @Test
    void revelaEmailComIdentidadeDoAdministradorLogado() {
        var service = mock(AuditoriaService.class);
        var securityUtils = mock(SecurityUtils.class);
        var usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("admin@example.com");
        when(securityUtils.getUsuarioLogado()).thenReturn(usuario);
        when(service.revelarEmail(42L, "admin@example.com")).thenReturn("usuario@example.com");
        var limiter = mock(RevelacaoEmailRateLimiter.class);
        var controller = new AuditoriaController(service, securityUtils, limiter);

        var resposta = controller.revelarEmail(42L);

        assertEquals("usuario@example.com", resposta.getBody().get("email"));
        assertEquals("no-store", resposta.getHeaders().getCacheControl());
        verify(service).revelarEmail(42L, "admin@example.com");
        verify(limiter).verificar(1L);
    }

    @Test
    void limiteDeRevelacaoECompartilhadoEntreAsDuasTelas() {
        var auditorias = mock(AuditoriaService.class);
        var usuarios = mock(UsuarioAdminService.class);
        var securityUtils = mock(SecurityUtils.class);
        var administrador = new Usuario();
        administrador.setId(1L);
        administrador.setEmail("admin@example.com");
        when(securityUtils.getUsuarioLogado()).thenReturn(administrador);
        when(auditorias.revelarEmail(42L, "admin@example.com")).thenReturn("usuario@example.com");
        when(usuarios.revelarEmail(42L)).thenReturn("usuario@example.com");
        var limiter = new RevelacaoEmailRateLimiter(Clock.systemUTC());
        var auditoriaController = new AuditoriaController(auditorias, securityUtils, limiter);
        var usuarioController = new AdminUsuarioController(usuarios, auditorias, securityUtils, limiter);

        for (int i = 0; i < 5; i++) {
            auditoriaController.revelarEmail(42L);
            usuarioController.revelarEmail(42L);
        }
        assertThrows(RevelacaoEmailRateLimiter.LimiteAtingidoException.class,
                () -> auditoriaController.revelarEmail(42L));
        assertThrows(RevelacaoEmailRateLimiter.LimiteAtingidoException.class,
                () -> usuarioController.revelarEmail(42L));
        verify(auditorias, times(5)).revelarEmail(42L, "admin@example.com");
        verify(usuarios, times(5)).revelarEmail(42L);
        assertEquals(429, new GlobalExceptionHandler().handleLimiteRevelacao().getStatusCode().value());
    }
}
