package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.ExclusaoContaInputDTO;
import app.ritmo.aplicacaoritmo.dto.PerfilInputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.BcryptSenhaLongaEncoder;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContaServiceTest {

    private SecurityUtils securityUtils;
    private UsuarioRepository usuarioRepository;
    private PasswordEncoder passwordEncoder;
    private AuditoriaService auditoriaService;
    private ContaService contaService;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        securityUtils = mock(SecurityUtils.class);
        usuarioRepository = mock(UsuarioRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        auditoriaService = mock(AuditoriaService.class);
        usuario = new Usuario(
                "Estudante",
                "estudante@example.com",
                "hash",
                Role.ROLE_ESTUDANTE,
                StatusCadastro.ATIVO,
                LocalDateTime.now()
        );
        when(securityUtils.getUsuarioLogado()).thenReturn(usuario);
        contaService = new ContaService(
                securityUtils,
                usuarioRepository,
                passwordEncoder,
                auditoriaService
        );
    }

    @Test
    void atualizaNomeSemExporSenhaNaAuditoria() {
        contaService.atualizarPerfil(new PerfilInputDTO("  Novo nome  ", "", "", ""));

        assertEquals("Novo nome", usuario.getNome());
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrar(
                "estudante@example.com",
                app.ritmo.aplicacaoritmo.domain.AcaoAuditoria.ATUALIZAR_PERFIL,
                "Atualizou o nome do perfil."
        );
    }

    @Test
    void exigeConfirmacaoDeSenhaAntesDeTrocarSenha() {
        when(passwordEncoder.matches("senha antiga", "hash")).thenReturn(true);

        contaService.atualizarPerfil(
                new PerfilInputDTO("Estudante", "senha antiga", "NovaSenha123!", "NovaSenha123!")
        );

        verify(passwordEncoder).encode("NovaSenha123!");
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrar(
                "estudante@example.com", AcaoAuditoria.ATUALIZAR_PERFIL, "Alterou a senha pela aplicação."
        );
    }

    @Test
    void trocaSenhaComEncoderDaAplicacao() {
        var encoder = new BcryptSenhaLongaEncoder();
        usuario.setSenha(encoder.encode("SenhaAntiga1!"));
        var service = new ContaService(securityUtils, usuarioRepository, encoder, auditoriaService);

        service.atualizarPerfil(new PerfilInputDTO("Estudante", "SenhaAntiga1!", "NovaSenha123!", "NovaSenha123!"));

        assertTrue(encoder.matches("NovaSenha123!", usuario.getSenha()));
        assertFalse(encoder.matches("SenhaAntiga1!", usuario.getSenha()));
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void rejeitaConfirmacaoDeSenhaDiferente() {
        when(passwordEncoder.matches("senha antiga", "hash")).thenReturn(true);

        assertThrows(NegocioException.class,
                () -> contaService.atualizarPerfil(
                        new PerfilInputDTO("Estudante", "senha antiga", "NovaSenha123!", "OutraSenha123!")));

        verify(usuarioRepository, never()).save(usuario);
        verify(auditoriaService, never()).registrar(any(), any(), any());
    }

    @Test
    void registraAlteracaoSimultaneaDeNomeESenhaPelaAplicacao() {
        when(passwordEncoder.matches("senha antiga", "hash")).thenReturn(true);

        contaService.atualizarPerfil(
                new PerfilInputDTO("Novo nome", "senha antiga", "NovaSenha123!", "NovaSenha123!")
        );

        assertEquals("Novo nome", usuario.getNome());
        verify(usuarioRepository).save(usuario);
        verify(auditoriaService).registrar(
                "estudante@example.com", AcaoAuditoria.ATUALIZAR_PERFIL,
                "Atualizou o nome e alterou a senha pela aplicação."
        );
    }

    @Test
    void rejeitaPerfilSemAlteracoesSemRegistrarAuditoria() {
        assertThrows(NegocioException.class,
                () -> contaService.atualizarPerfil(new PerfilInputDTO("Estudante", "", "", "")));

        verify(usuarioRepository, never()).save(usuario);
        verify(auditoriaService, never()).registrar(any(), any(), any());
    }

    @Test
    void rejeitaSenhaAtualIncorretaSemSalvarAlteracoes() {
        when(passwordEncoder.matches("incorreta", "hash")).thenReturn(false);

        assertThrows(
                NegocioException.class,
                () -> contaService.atualizarPerfil(
                        new PerfilInputDTO("Outro nome", "incorreta", "NovaSenha123!", "NovaSenha123!")
                )
        );

        verify(usuarioRepository, never()).save(usuario);
        verify(auditoriaService, never()).registrar(any(), any(), any());
    }

    @Test
    void anonimizaRegistrosAntesDeExcluirContaDoEstudante() {
        when(passwordEncoder.matches("senha", "hash")).thenReturn(true);

        contaService.excluirConta(new ExclusaoContaInputDTO("senha", true));

        verify(auditoriaService).registrarComDetalhes(
                "estudante@example.com",
                app.ritmo.aplicacaoritmo.domain.AcaoAuditoria.EXCLUIR_CADASTRO,
                "O usuário solicitou a exclusão da própria conta.",
                null,
                usuario,
                null,
                null
        );
        var ordem = org.mockito.Mockito.inOrder(auditoriaService, usuarioRepository);
        ordem.verify(auditoriaService).anonimizarUsuario(usuario);
        ordem.verify(usuarioRepository).delete(usuario);
    }

    @Test
    void impedeExclusaoDoUnicoAdministradorAtivo() {
        usuario.setRole(Role.ROLE_ADMIN);
        usuario.setStatus(StatusCadastro.ATIVO);
        when(passwordEncoder.matches("senha", "hash")).thenReturn(true);
        when(usuarioRepository.findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO))
                .thenReturn(List.of(usuario));

        assertThrows(
                NegocioException.class,
                () -> contaService.excluirConta(new ExclusaoContaInputDTO("senha", true))
        );

        verify(usuarioRepository, never()).delete(usuario);
    }

    @Test
    void permiteAutoexclusaoDoAdministradorQuandoOutroAdministradorEstaAtivo() {
        usuario.setRole(Role.ROLE_ADMIN);
        usuario.setStatus(StatusCadastro.ATIVO);
        when(passwordEncoder.matches("senha", "hash")).thenReturn(true);
        when(usuarioRepository.findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO))
                .thenReturn(List.of(usuario, new Usuario()));

        contaService.excluirConta(new ExclusaoContaInputDTO("senha", true));

        verify(auditoriaService).anonimizarUsuario(usuario);
        verify(usuarioRepository).delete(usuario);
    }
}
