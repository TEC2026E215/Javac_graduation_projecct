package com.example.demo;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // 誰でもアクセスできるもの(ログイン画面と、CSS・JS・画像)
                .requestMatchers("/", "/html/login.html", "/css/**", "/js/**", "/img/**").permitAll()
                // 教員(TEACHER)だけが使える画面とAPI
                .requestMatchers(
                        "/html/teachar_main.html",
                        "/html/teachar_review_list.html",
                        "/html/reg_del.html",
                        "/api/teacher/**").hasRole("TEACHER")
                // それ以外は、ログインしていれば誰でも使える(学生・教員)
                .anyRequest().authenticated()
            )
            .formLogin(login -> login
                .loginPage("/html/login.html")
                .loginProcessingUrl("/api/login")
                .usernameParameter("loginId")
                // ログイン成功時: 教員は教員ホーム、学生は学生ホームへ
                .successHandler(loginSuccessHandler())
                .failureUrl("/html/login.html?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/api/logout")
                .logoutSuccessUrl("/html/login.html")
                .permitAll()
            )
            // 権限がないとき: APIはJSONで403、画面は学生ホームへ移動
            .exceptionHandling(ex -> ex.accessDeniedHandler(accessDeniedHandler()));

        return http.build();
    }

    private AuthenticationSuccessHandler loginSuccessHandler() {
        return (request, response, authentication) -> {
            boolean teacher = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
            response.sendRedirect(request.getContextPath()
                    + (teacher ? "/html/teachar_main.html" : "/html/main.html"));
        };
    }

    private AccessDeniedHandler accessDeniedHandler() {
        return (request, response, accessDeniedException) -> {
            if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"success\":false,\"message\":\"この操作は教員のみ行えます。\"}");
            } else {
                response.sendRedirect(request.getContextPath() + "/html/main.html");
            }
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // パスワードを安全にハッシュ化するエンコーダー
        return new BCryptPasswordEncoder();
    }
}
