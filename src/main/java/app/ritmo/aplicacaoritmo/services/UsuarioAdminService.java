package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.InativacaoCadastroInputDTO;
import app.ritmo.aplicacaoritmo.dto.UsuarioAdminDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.infra.security.EmailMask;
import app.ritmo.aplicacaoritmo.infra.security.SecurityUtils;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioAdminService {
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final SecurityUtils securityUtils;
    private final Clock clock;

    public List<UsuarioAdminDTO> listar(StatusCadastro status) {
        List<Usuario> usuarios = status == null
                ? usuarioRepository.findAllByOrderByDataCadastroDesc()
                : usuarioRepository.findByStatusOrderByDataCadastroDesc(status);

        return usuarios.stream()
                .map(usuario -> new UsuarioAdminDTO(
                        usuario.getId(),
                        usuario.getNome(),
                        EmailMask.mask(usuario.getEmail()),
                        usuario.getRole(),
                        usuario.getStatus(),
                        usuario.getMotivoInativacao(),
                        usuario.getInativadoEm(),
                        usuario.getInativadoAte()
                ))
                .toList();
    }

    @Transactional
    public void inativar(Long usuarioId, InativacaoCadastroInputDTO dto) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.getStatus() == StatusCadastro.INATIVO) {
            throw new NegocioException("Este cadastro já está inativo.");
        }
        if (dto == null || dto.motivo() == null || dto.motivo().isBlank()) {
            throw new NegocioException("Informe o motivo da inativação.");
        }
        if (dto.inativadoAte() == null || !dto.inativadoAte().isAfter(LocalDateTime.now(clock))) {
            throw new NegocioException("Informe uma data e hora futuras para o fim da inativação.");
        }
        if (usuario.getRole() == Role.ROLE_ADMIN) {
            long adminsAtivos = usuarioRepository
                    .findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO)
                    .size();
            if (adminsAtivos <= 1) {
                throw new NegocioException("Não é possível inativar o único administrador ativo.");
            }
        }

        usuario.setStatus(StatusCadastro.INATIVO);
        usuario.setMotivoInativacao(dto.motivo().trim());
        usuario.setInativadoEm(LocalDateTime.now(clock));
        usuario.setInativadoAte(dto.inativadoAte());
        usuarioRepository.save(usuario);
        auditoriaService.registrarComDetalhes(
                securityUtils.getUsuarioLogado().getEmail(),
                AcaoAuditoria.INATIVAR_CADASTRO,
                "Inativou um cadastro até " + dto.inativadoAte() + ".",
                null, usuario, null, null
        );
    }

    @Transactional
    public void reativar(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.getStatus() != StatusCadastro.INATIVO) {
            throw new NegocioException("Somente cadastros inativos podem ser reativados.");
        }
        usuario.setStatus(StatusCadastro.ATIVO);
        usuario.setMotivoInativacao(null);
        usuario.setInativadoEm(null);
        usuario.setInativadoAte(null);
        usuarioRepository.save(usuario);
        auditoriaService.registrarComDetalhes(
                securityUtils.getUsuarioLogado().getEmail(),
                AcaoAuditoria.REATIVAR_CADASTRO,
                "Reativou um cadastro.",
                null, usuario, null, null
        );
    }

    @Transactional
    public void promover(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.getRole() == Role.ROLE_ADMIN) {
            throw new NegocioException("Este usuário já é administrador.");
        }
        if (usuario.getStatus() != StatusCadastro.ATIVO) {
            throw new NegocioException("Somente cadastros ativos podem ser promovidos.");
        }

        usuario.setRole(Role.ROLE_ADMIN);
        usuarioRepository.save(usuario);
        auditoriaService.registrarComDetalhes(
                securityUtils.getUsuarioLogado().getEmail(),
                AcaoAuditoria.PROMOVER_ADMINISTRADOR,
                "Promoveu um usuário a administrador.",
                null, usuario, null, null
        );
    }

    @Transactional
    public void excluir(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        if (usuario.getRole() == Role.ROLE_ADMIN) {
            long adminsAtivos = usuarioRepository
                    .findByRoleAndStatus(Role.ROLE_ADMIN, StatusCadastro.ATIVO)
                    .size();
            if (adminsAtivos <= 1) {
                throw new NegocioException("Não é possível excluir o único administrador ativo.");
            }
        }

        String administradorEmail = securityUtils.getUsuarioLogado().getEmail();
        auditoriaService.registrarComDetalhes(
                administradorEmail,
                AcaoAuditoria.EXCLUIR_CADASTRO,
                "Excluiu permanentemente um cadastro.",
                null,
                usuario,
                null,
                null
        );
        auditoriaService.anonimizarUsuario(usuario);
        usuarioRepository.delete(usuario);
    }

    @Transactional
    public String revelarEmail(Long usuarioId) {
        Usuario usuario = buscar(usuarioId);
        Usuario administrador = securityUtils.getUsuarioLogado();
        auditoriaService.registrarComDetalhes(
                administrador.getEmail(),
                AcaoAuditoria.REVELAR_EMAIL,
                "Administrador visualizou o e-mail de um usuário.",
                null,
                usuario,
                null,
                null
        );
        return usuario.getEmail();
    }

    private Usuario buscar(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new NegocioException("Usuário não encontrado."));
    }
}
