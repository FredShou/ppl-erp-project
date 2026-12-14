package com.ppl.erp.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final String username;
    private final String password;

    public AdminBootstrap(JdbcClient jdbc, PasswordEncoder passwords,
                          @Value("${ERP_BOOTSTRAP_USERNAME:admin}") String username,
                          @Value("${ERP_BOOTSTRAP_PASSWORD:}") String password) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.username = AccountDirectory.normalizeUsername(username);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.isEmpty()) {
            return;
        }
        jdbc.sql("SELECT id FROM erp_security_guard WHERE id = 1 FOR UPDATE").query(Integer.class).single();
        if (jdbc.sql("SELECT COUNT(*) FROM erp_user").query(Long.class).single() != 0) {
            return;
        }
        AccountAdmin.validateUsername(username);
        if (!AccountDirectory.INITIAL_PASSWORD.equals(password)) {
            AccountDirectory.validateNewPassword(password);
        }
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, administrator,
                            super_administrator, password_change_required)
                        VALUES (:username, '系统管理员', :password, TRUE, TRUE, TRUE)
                        """)
                .param("username", username).param("password", passwords.encode(password)).update();
    }
}
