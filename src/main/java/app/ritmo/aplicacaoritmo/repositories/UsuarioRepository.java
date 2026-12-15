package app.ritmo.aplicacaoritmo.repositories;

import app.ritmo.aplicacaoritmo.domain.Usuario;
import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmailHash(String emailHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.emailHash = :emailHash")
    Optional<Usuario> buscarPorEmailHashComBloqueio(@Param("emailHash") String emailHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> buscarPorIdComBloqueio(@Param("id") Long id);

    default Optional<Usuario> findByEmail(String email) {
        return findByEmailHash(app.ritmo.aplicacaoritmo.infra.security.EmailHash.of(email));
    }

    List<Usuario> findAllByOrderByDataCadastroDesc();

    List<Usuario> findByStatusOrderByDataCadastroDesc(StatusCadastro status);

    List<Usuario> findByStatusAndInativadoAteLessThanEqual(StatusCadastro status, LocalDateTime inativadoAte);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Usuario> findByRoleAndStatus(Role role, StatusCadastro status);

    long countByStatus(StatusCadastro status);

    long countByDataCadastroGreaterThanEqualAndDataCadastroLessThan(
            LocalDateTime inicio,
            LocalDateTime fim
    );
}
