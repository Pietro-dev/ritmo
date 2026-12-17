package app.ritmo.aplicacaoritmo.infra.security;

import app.ritmo.aplicacaoritmo.domain.StatusCadastro;
import app.ritmo.aplicacaoritmo.repositories.UsuarioRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class LoginFalhouHandler implements AuthenticationFailureHandler {
    private final UsuarioRepository usuarioRepository;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException, ServletException {
            String email = request.getParameter("email");
            var usuarioEncontrado = email == null
                    ? java.util.Optional.<app.ritmo.aplicacaoritmo.domain.Usuario>empty()
                    : usuarioRepository.findByEmail(email);
            if (usuarioEncontrado.isPresent()
                    && usuarioEncontrado.get().getStatus() == StatusCadastro.PENDENTE_VERIFICACAO_EMAIL) {
                response.sendRedirect("/login?verificacaoPendente");
                return;
            }
            if (usuarioEncontrado.isPresent()
                    && usuarioEncontrado.get().getStatus() == StatusCadastro.INATIVO) {
                request.getSession().setAttribute("motivoInativacao", usuarioEncontrado.get().getMotivoInativacao());
                request.getSession().setAttribute("inativadoAte", usuarioEncontrado.get().getInativadoAte());
                response.sendRedirect("/login?inativo");
                return;
            }
            response.sendRedirect("/login?erro");
    }
}
