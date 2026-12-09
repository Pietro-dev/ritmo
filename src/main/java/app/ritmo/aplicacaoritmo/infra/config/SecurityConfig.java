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

    // bean para gerar bcrypt com salt da senha, disponível para toda a aplicação
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // cadeia de filtros de segurança da aplicação
    @Bean public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(
                        "/cadastro",
                        "/login",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/icons8-book-32.png",
                        "/termos-de-uso",
                        "/politica-de-privacidade"
                ).permitAll()
                .requestMatchers("/admin/**").hasAuthority(Role.ROLE_ADMIN.name()) // bloqueia algumas rotas para usuários não admin
                .anyRequest()
                .authenticated() // rotas fora das regras anteriores exigem autenticação
                )
                .addFilterBefore(
                        usuarioSessionStatusFilter, // verifica se a conta está inativa
                        UsernamePasswordAuthenticationFilter.class
                )
                .formLogin(form -> form // configura login por formulário
                        .loginPage("/login")
                        .usernameParameter("email") // campo identificador de login
                        .successHandler(loginBemSucedidoHandler) // adicao do handler de login na sequencia de filtros de segurança
                        .failureHandler(loginFalhouHandler) // handler para login mal sucedido
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessHandler(logoutBemSucedidoHandler) // adicao do handler de logout na sequencia de filtros de segurança
                        .invalidateHttpSession(true) // remove sessão do servidor
                        .deleteCookies("JSESSIONID")
                        .permitAll()
                );
        return http.build(); }
}
