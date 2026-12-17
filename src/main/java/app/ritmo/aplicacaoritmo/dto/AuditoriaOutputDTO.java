package app.ritmo.aplicacaoritmo.dto;

import app.ritmo.aplicacaoritmo.domain.AcaoAuditoria;
import app.ritmo.aplicacaoritmo.domain.Auditoria;
import app.ritmo.aplicacaoritmo.infra.security.EmailMask;

import java.time.LocalDateTime;

public record AuditoriaOutputDTO(
        Long id,
        LocalDateTime dataHora,
        String usuarioEmailMascarado,
        AcaoAuditoria acao,
        String descricao,
        String filtrosUtilizados
) {
    public static AuditoriaOutputDTO fromEntity(Auditoria auditoria) {
        return new AuditoriaOutputDTO(
                auditoria.getId(),
                auditoria.getDataHora(),
                auditoria.isUsuarioAnonimizado()
                        ? "Usuário excluído"
                        : auditoria.getUsuarioEmailHash() == null
                        ? "Responsável (e-mail não armazenado)"
                        : EmailMask.mask(auditoria.getUsuarioEmail()),
                auditoria.getAcao(),
                auditoria.getDescricao(),
                auditoria.getFiltrosUtilizados()
        );
    }
}
