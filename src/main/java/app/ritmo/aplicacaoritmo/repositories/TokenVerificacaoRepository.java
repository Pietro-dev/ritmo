package app.ritmo.aplicacaoritmo.repositories;

import app.ritmo.aplicacaoritmo.domain.TokenVerificacao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface TokenVerificacaoRepository extends JpaRepository<TokenVerificacao, Long> {
    boolean existsByJti(UUID jti);

    boolean existsByJtiAndFinalidade(UUID jti, String finalidade);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select token from TokenVerificacao token
            where token.tokenHash = :hash
              and token.finalidade = :finalidade
              and token.expiresAt > :agora
              and token.consumedAt is null
            """)
    Optional<TokenVerificacao> buscarValidoParaConsumo(
            @Param("hash") String hash,
            @Param("finalidade") String finalidade,
            @Param("agora") LocalDateTime agora
    );

    int deleteByExpiresAtBefore(LocalDateTime limite);

    boolean existsByUsuarioIdAndFinalidadeAndExpiresAtAfter(Long usuarioId, String finalidade, LocalDateTime instante);

    List<TokenVerificacao> findByFinalidadeAndExpiresAtBeforeAndUsuarioIdIsNotNull(
            String finalidade,
            LocalDateTime limite
    );
}
