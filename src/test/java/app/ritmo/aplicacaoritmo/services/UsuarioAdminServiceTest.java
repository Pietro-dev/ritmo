package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.InativacaoCadastroInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioAdminServiceTest {
    private UsuarioRepository usuarioRepository;
    private UsuarioAdminService service;
    private AuditoriaService auditoriaService;
    private Usuario admin;
    private InativacaoCadastroInputDTO dto;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        SecurityUtils securityUtils = mock(SecurityUtils.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
        auditoriaService = mock(AuditoriaService.class);
        service = new UsuarioAdminService(usuarioRepository, auditoriaService, securityUtils, clock);
        admin = new Usuario("Admin", "admin@example.com", "hash", Role.ROLE_ADMIN,
                StatusCadastro.ATIVO, LocalDateTime.now());
        admin.setId(1L);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(securityUtils.getUsuarioLogado()).thenReturn(admin);
        dto = new InativacaoCadastroInputDTO("Motivo", LocalDateTime.of(2026, 2, 1, 12, 0));
    }

    @Test
    void impedeInativarOUnicoAdministradorAtivo() {
        when(usuarioRepository.findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO))
                .thenReturn(List.of(admin));

        assertThrows(NegocioException.class, () -> service.inativar(1L, dto));

        assertEquals(StatusCadastro.ATIVO, admin.getStatus());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void permiteInativarAdministradorQuandoHaOutroAtivo() {
        when(usuarioRepository.findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO))
                .thenReturn(List.of(admin, new Usuario()));

        service.inativar(1L, dto);

        assertEquals(StatusCadastro.INATIVO, admin.getStatus());
    }

    @Test
    void registraExclusaoAntesDeDesvincularOAlvo() {
        Usuario estudante = new Usuario("Estudante", "estudante@example.com", "hash", Role.ROLE_ESTUDANTE,
                StatusCadastro.ATIVO, LocalDateTime.now());
        estudante.setId(2L);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(estudante));

        service.excluir(2L);

        var ordem = org.mockito.Mockito.inOrder(auditoriaService, usuarioRepository);
        ordem.verify(auditoriaService).registrarComDetalhes(
                "admin@example.com", AcaoAuditoria.EXCLUIR_CADASTRO,
                "Excluiu permanentemente um cadastro.", null, estudante, null, null);
        ordem.verify(auditoriaService).anonimizarUsuario(estudante);
        ordem.verify(usuarioRepository).delete(estudante);
    }

    @Test
    void naoGravaTextoLivreNaAuditoriaDeInativacao() {
        Usuario estudante = new Usuario("Estudante", "estudante@example.com", "hash", Role.ROLE_ESTUDANTE,
                StatusCadastro.ATIVO, LocalDateTime.now());
        estudante.setId(2L);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(estudante));
        var motivo = new InativacaoCadastroInputDTO("Estudante estudante@example.com",
                LocalDateTime.of(2026, 2, 1, 12, 0));

        service.inativar(2L, motivo);

        verify(auditoriaService).registrarComDetalhes("admin@example.com", AcaoAuditoria.INATIVAR_CADASTRO,
                "Inativou um cadastro até 2026-02-01T12:00.", null, estudante, null, null);
    }
}
