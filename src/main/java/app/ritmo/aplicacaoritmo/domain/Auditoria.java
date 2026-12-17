package app.ritmo.aplicacaoritmo.domain;

import jakarta.persistence.*;
import app.ritmo.aplicacaoritmo.infra.security.EmailHash;
import lombok.Getter;
import lombok.NoArgsConstructor;
import app.ritmo.aplicacaoritmo.infra.config.ClockConfig;

import java.time.LocalDateTime;

@Entity
@Table(name = "auditorias")
@Getter
@NoArgsConstructor
public class Auditoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Convert(converter = app.ritmo.aplicacaoritmo.infra.security.EmailEncryptionConverter.class)
    @Column(name = "usuario_email", length = 1024)
    private String usuarioEmail;

    @Column(name = "usuario_email_hash", length = 64)
    private String usuarioEmailHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 80)
    private AcaoAuditoria acao;

    @Column(nullable = false, length = 1000)
    private String descricao;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Usuario actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id")
    private Usuario targetUser;

    @Column(name = "filtros_utilizados", length = 1000)
    private String filtrosUtilizados;

    @Column(length = 64)
    private String ip;

    @Column(name = "user_agent", length = 1000)
    private String userAgent;

    @Column(name = "versao_termo", length = 50)
    private String versaoTermo;

    @Column(name = "usuario_anonimizado", nullable = false)
    private boolean usuarioAnonimizado;

    public Auditoria(String usuarioEmail, AcaoAuditoria acao, String descricao) {
        this(usuarioEmail, acao, descricao, null, null, null, null, null, null);
    }

    public Auditoria(
            String usuarioEmail,
            AcaoAuditoria acao,
            String descricao,
            Usuario actor,
            Usuario targetUser,
            String filtrosUtilizados,
            String ip,
            String userAgent,
            String versaoTermo
    ) {
        this.usuarioEmail = usuarioEmail == null ? null : usuarioEmail.trim().toLowerCase();
        this.usuarioEmailHash = EmailHash.of(usuarioEmail);
        this.acao = acao;
        this.descricao = descricao;
        this.actor = actor;
        this.targetUser = targetUser;
        this.filtrosUtilizados = filtrosUtilizados;
        this.ip = ip;
        this.userAgent = userAgent;
        this.versaoTermo = versaoTermo;
        this.dataHora = LocalDateTime.now(java.time.Clock.system(ClockConfig.ZONA_BRASIL));
    }

    public void anonimizarEmail() {
        usuarioEmail = null;
        usuarioEmailHash = null;
        usuarioAnonimizado = true;
    }

    public void definirDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }
}
