package app.ritmo.aplicacaoritmo.services;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Auditoria;
import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.dto.AuditoriaOutputDTO;
import app.ritmo.aplicacaoritmo.exceptions.NegocioException;
import app.ritmo.aplicacaoritmo.repositories.AuditoriaRepository;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final AuditoriaRepository repository;
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public void registrar(String usuarioEmail, AcaoAuditoria acao, String descricao) {
        registrarComDetalhes(usuarioEmail, acao, descricao, null, null, null, null);
    }

    @Transactional
    public void registrarComDetalhes(
            String usuarioEmail,
            AcaoAuditoria acao,
            String descricao,
            String filtrosUtilizados,
            Usuario targetUser,
            String ip,
            String userAgent
    ) {
        if (acao == null) {
            throw new NegocioException("A ação da auditoria é obrigatória");
        }

        if (descricao == null || descricao.isBlank()) {
            throw new NegocioException("A descrição da auditoria é obrigatória");
        }

        Usuario actor = usuarioEmail == null
                ? null
                : usuarioRepository.findByEmail(usuarioEmail).orElse(null);
        RequestMetadata metadata = requestMetadata();
        repository.save(new Auditoria(
                normalizarEmail(usuarioEmail),
                acao,
                descricao.trim(),
                actor,
                targetUser,
                limitar(filtrosUtilizados, 1000),
                ip == null ? metadata.ip() : limitar(ip, 64),
                userAgent == null ? metadata.userAgent() : limitar(userAgent, 1000),
                null
        ));
    }

    @Transactional
    public Page<AuditoriaOutputDTO> pesquisar(
            String email,
            LocalDate inicio,
            LocalDate fim,
            Pageable pageable
    ) {
        LocalDateTime inicioDateTime = null;
        LocalDateTime fimDateTime = null;
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new NegocioException("A data inicial não pode ser posterior à data final");
        }

        if (inicio != null ){
            inicioDateTime = inicio.atStartOfDay();
        }

        if (fim != null) {
            fimDateTime = fim.plusDays(1).atStartOfDay();
        }

        String emailNormalizado = EmailHash.of(email);

        return repository.pesquisar(emailNormalizado, inicioDateTime, fimDateTime, pageable)
                .map(AuditoriaOutputDTO::fromEntity);
    }

    @Transactional
    public void anonimizarUsuario(Usuario usuario) {
        repository.anonimizarPorUsuarioId(usuario.getId());
        repository.anonimizarPorEmailHash(EmailHash.of(usuario.getEmail()));
    }

    @Transactional
    public String revelarEmail(Long auditoriaId, String administradorEmail) {
        Auditoria auditoria = repository.findByIdAndUsuarioEmailHashIsNotNull(auditoriaId)
                .orElseThrow(() -> new NegocioException("Não há e-mail disponível para este registro."));
        Usuario alvo = usuarioRepository.findByEmailHash(auditoria.getUsuarioEmailHash())
                .orElseThrow(() -> new NegocioException("O e-mail deste registro não está mais disponível."));
        String administradorMascarado = app.ritmo.aplicacaoritmo.infra.security.EmailMask
                .mask(administradorEmail);
        String alvoMascarado = app.ritmo.aplicacaoritmo.infra.security.EmailMask.mask(alvo.getEmail());
        registrarComDetalhes(
                administradorEmail,
                AcaoAuditoria.REVELAR_EMAIL,
                "Administrador (" + administradorMascarado + ") visualizou o e-mail do usuário ("
                        + alvoMascarado + ").",
                null,
                alvo,
                null,
                null
        );
        return alvo.getEmail();
    }

    private String normalizarEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }

        return email.trim().toLowerCase();
    }

    private String limitar(String valor, int limite) {
        return valor == null || valor.length() <= limite ? valor : valor.substring(0, limite);
    }

    private RequestMetadata requestMetadata() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return new RequestMetadata(null, null);
        }
        return new RequestMetadata(
                limitar(attributes.getRequest().getRemoteAddr(), 64),
                limitar(attributes.getRequest().getHeader("User-Agent"), 1000)
        );
    }

    private record RequestMetadata(String ip, String userAgent) {
    }
}
