package app.ritmo.aplicacaoritmo.infra.config;

import app.ritmo.aplicacaoritmo.domain.Role;
import app.ritmo.aplicacaoritmo.infra.security.LoginBemSucedidoHandler;
import app.ritmo.aplicacaoritmo.infra.security.LoginFalhouHandler;
import app.ritmo.aplicacaoritmo.infra.security.LogoutBemSucedidoHandler;
import app.ritmo.aplicacaoritmo.infra.security.UsuarioSessionStatusFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    // injeção dos handlers de login e logout
    private final LoginBemSucedidoHandler loginBemSucedidoHandler;
    private final LoginFalhouHandler loginFalhouHandler;
    private final LogoutBemSucedidoHandler logoutBemSucedidoHandler;
    private final UsuarioSessionStatusFilter usuarioSessionStatusFilter;

    // bean de criptografia, disponível para toda a aplicação
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new app.ritmo.aplicacaoritmo.infra.security.BcryptSenhaLongaEncoder();
    }

    @Bean public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/cadastro",
                        "/cadastro/**",
                        "/login",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/icons8-book-32.png",
                        "/termos-de-uso",
                        "/politica-de-privacidade",
                        "/autorizar-cadastro",
                        "/confirmar-email",
                        "/reenviar-confirmacao",
                        "/recuperar-senha",
                        "/redefinir-senha"
                ).permitAll()
                .requestMatchers("/admin/**").hasAuthority(Role.ROLE_ADMIN.name())
                .anyRequest()
                .authenticated()
                )
                .addFilterBefore(
                        usuarioSessionStatusFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("email")
                        // adicao do handler de login na sequencia de filtros de segurança
                        .successHandler(loginBemSucedidoHandler)
                        .failureHandler(loginFalhouHandler)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        // adicao do handler de logout na sequencia de filtros de segurança
                        .logoutSuccessHandler(logoutBemSucedidoHandler)
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                );
        return http.build(); }
}
