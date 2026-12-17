package app.ritmo.aplicacaoritmo.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tokens_verificacao")
@Getter
@NoArgsConstructor
public class TokenVerificacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private UUID jti;

    @Column(name = "token_hash", unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false, length = 30)
    private String finalidade;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    public TokenVerificacao(
            UUID jti,
            String tokenHash,
            String finalidade,
            Long usuarioId,
            LocalDateTime expiresAt
    ) {
        this.jti = jti;
        this.tokenHash = tokenHash;
        this.finalidade = finalidade;
        this.usuarioId = usuarioId;
        this.expiresAt = expiresAt;
    }

    public void consumir(LocalDateTime quando) {
        if (consumedAt != null) {
            throw new IllegalStateException("Este token já foi utilizado.");
        }
        consumedAt = quando;
    }
}
