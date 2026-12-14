package com.ppl.erp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ppl.erp.security.AccountAdmin;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "erp.mail.from=system@example.test")
@AutoConfigureMockMvc
class PplErpApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private PasswordEncoder passwords;

    @Autowired
    private AccountAdmin accountAdmin;

    @Autowired
    private PlatformTransactionManager transactions;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void publicAndProtectedRoutesUseTheExpectedSecurityPolicy() throws Exception {
        mvc.perform(get("/api/ping")).andExpect(status().isOk());
        mvc.perform(get("/api/base-config/country-regions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/security/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/session-status")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
        mvc.perform(post("/api/auth/login"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(419));
    }

    @Test
    void successfulLoginReplacesPreviousSession() throws Exception {
        String username = "session-test-" + UUID.randomUUID();
        String password = UUID.randomUUID().toString();
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, administrator)
                        VALUES (:username, :username, :hash, TRUE)
                        """).param("username", username).param("hash", passwords.encode(password)).update();
        try {
            Cookie[] first = login(username, password);
            mvc.perform(get("/api/auth/me").cookie(first)).andExpect(status().isOk());
            mvc.perform(get("/api/auth/session-status").cookie(first[0]))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(4012));
            mvc.perform(get("/api/auth/me").cookie(first).with(request -> {
                request.setRemoteAddr("192.0.2.10");
                return request;
            })).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(4012));
            long lastAccess = lastAccess(username);
            mvc.perform(get("/api/auth/session-status").cookie(first)).andExpect(status().isNoContent());
            assertThat(lastAccess(username)).isEqualTo(lastAccess);

            Cookie[] second = login(username, password);
            mvc.perform(get("/api/security/sessions").cookie(second))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.records[?(@.username == '%s')]", username).value(hasSize(1)));
            mvc.perform(get("/api/auth/session-status").cookie(first))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(4011));
            mvc.perform(get("/api/auth/me").cookie(first))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(4011));
            mvc.perform(get("/api/auth/me").cookie(second)).andExpect(status().isOk());
        } finally {
            jdbc.sql("DELETE FROM erp_user WHERE username = :username").param("username", username).update();
            jdbc.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :username").param("username", username).update();
        }
    }

    private long lastAccess(String username) {
        return jdbc.sql("SELECT LAST_ACCESS_TIME FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :username")
                .param("username", username).query(Long.class).single();
    }

    @Test
    void accountCreationNotifiesAfterCommitAndSurvivesMailFailure() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminName = "mail-admin-" + suffix;
        String username = "mail-user-" + suffix;
        String failedMailUser = "mail-failed-" + suffix;
        String adminPassword = "P" + suffix;
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, administrator)
                        VALUES (:username, :username, :hash, TRUE)
                        """).param("username", adminName).param("hash", passwords.encode(adminPassword)).update();
        try {
            Cookie[] admin = login(adminName, adminPassword);
            var form = new HashMap<String, Object>(Map.of(
                    "username", username, "displayName", "测试用户", "email", "new-user@example.test",
                    "administrator", false, "locked", false, "webReports", false, "roleIds", List.of(), "groups", List.of()));
            long adminId = jdbc.sql("SELECT id FROM erp_user WHERE username = :username")
                    .param("username", adminName).query(Long.class).single();

            new TransactionTemplate(transactions).executeWithoutResult(transaction -> {
                accountAdmin.create(json.convertValue(form, AccountAdmin.UserForm.class), adminId);
                verifyNoInteractions(mailSender);
                transaction.setRollbackOnly();
            });
            verifyNoInteractions(mailSender);

            authenticatedPost("/api/security/users", admin, form)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            var captured = ArgumentCaptor.forClass(SimpleMailMessage.class);
            verify(mailSender).send(captured.capture());
            var mail = captured.getValue();
            assertThat(mail.getFrom()).isEqualTo("system@example.test");
            assertThat(mail.getTo()).containsExactly("new-user@example.test");
            assertThat(mail.getSubject()).isEqualTo("PPL ERP 账号创建成功");
            assertThat(mail.getText()).contains("测试用户", username, "首次登录").doesNotContain("123456");

            doThrow(new MailSendException("SMTP unavailable")).when(mailSender).send(any(SimpleMailMessage.class));
            form.put("username", failedMailUser);
            authenticatedPost("/api/security/users", admin, form)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            assertThat(jdbc.sql("SELECT id FROM erp_user WHERE username = :username")
                    .param("username", failedMailUser).query(Long.class).optional()).isPresent();
        } finally {
            jdbc.sql("DELETE FROM erp_user WHERE username IN (:names)")
                    .param("names", List.of(adminName, username, failedMailUser)).update();
            jdbc.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :username")
                    .param("username", adminName).update();
        }
    }

    @Test
    void initialAndResetPasswordsRequireChangingBeforeUse() throws Exception {
        String suffix = UUID.randomUUID().toString();
        String adminName = "admin-test-" + suffix;
        String username = "initial-test-" + suffix;
        String adminPassword = "P" + suffix;
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, administrator, super_administrator)
                        VALUES (:username, :username, :hash, TRUE, TRUE)
                        """).param("username", adminName).param("hash", passwords.encode(adminPassword)).update();
        try {
            Cookie[] admin = login(adminName, adminPassword);
            mvc.perform(get("/api/auth/me").cookie(admin)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.permissions").value(hasItem("SUPER_ADMIN")));
            var form = Map.of(
                    "username", username, "displayName", username, "administrator", true, "locked", false,
                    "webReports", false, "roleIds", new long[0], "groups", new long[0]);
            var created = authenticatedPost("/api/security/users", admin, form)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0)).andReturn();
            long id = json.readTree(created.getResponse().getContentAsString()).path("data").asLong();

            Cookie[] initial = login(username, "123456");
            mvc.perform(get("/api/auth/me").cookie(initial)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.passwordChangeRequired").value(true));
            mvc.perform(get("/api/security/users").cookie(initial)).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(4031));
            mvc.perform(get("/api/base-config/currencies").cookie(initial)).andExpect(status().isForbidden());

            for (String invalid : new String[] {"Abcd1234", "alphabetic", "123456789"}) {
                authenticatedPost("/api/auth/password", initial,
                        Map.of("newPassword", invalid))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(1));
            }
            authenticatedPost("/api/auth/password", initial, Map.of("newPassword", "NinePwd12"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            mvc.perform(get("/api/auth/me").cookie(initial)).andExpect(status().isUnauthorized());

            Cookie[] updated = login(username, "NinePwd12");
            mvc.perform(get("/api/auth/me").cookie(updated)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.passwordChangeRequired").value(false));
            mvc.perform(get("/api/security/users").cookie(updated)).andExpect(status().isOk());
            authenticatedPost("/api/auth/password", updated, Map.of("newPassword", "OtherPwd12"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(1));
            authenticatedPost("/api/auth/password", updated, Map.of("currentPassword", "wrong", "newPassword", "OtherPwd12"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(1));
            authenticatedPost("/api/security/users", updated, form)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("只有超级管理员可以创建管理员账号"));
            long superId = jdbc.sql("SELECT id FROM erp_user WHERE username = :name").param("name", adminName)
                    .query(Long.class).single();
            authenticatedPost("/api/security/users/" + superId + "/reset-password", updated, Map.of())
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("超级管理员账号受保护"));
            String superSession = jdbc.sql("SELECT PRIMARY_ID FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :name")
                    .param("name", adminName).query(String.class).single();
            var token = csrfFor(updated);
            mvc.perform(delete("/api/security/sessions/" + superSession).cookie(updated)
                            .header(token.get("headerName").asText(), token.get("token").asText()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(1));
            mvc.perform(get("/api/auth/me").cookie(admin)).andExpect(status().isOk());

            authenticatedPost("/api/auth/password", updated, Map.of("currentPassword", "NinePwd12", "newPassword", "OtherPwd12"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            updated = login(username, "OtherPwd12");
            String ordinarySession = jdbc.sql("SELECT PRIMARY_ID FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :name")
                    .param("name", username).query(String.class).single();
            var revokeToken = csrfFor(admin);
            mvc.perform(delete("/api/security/sessions/" + ordinarySession).cookie(admin)
                            .header(revokeToken.get("headerName").asText(), revokeToken.get("token").asText()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            mvc.perform(get("/api/auth/me").cookie(updated)).andExpect(status().isUnauthorized());
            updated = login(username, "OtherPwd12");

            authenticatedPost("/api/security/users/" + id + "/reset-password", admin, Map.of())
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            mvc.perform(get("/api/auth/me").cookie(updated)).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/auth/me").cookie(login(username, "123456"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.passwordChangeRequired").value(true));
        } finally {
            jdbc.sql("DELETE FROM erp_user WHERE username IN (:names)").param("names", java.util.List.of(adminName, username)).update();
            jdbc.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME IN (:names)")
                    .param("names", java.util.List.of(adminName, username)).update();
        }
    }

    @Test
    void administratorsCanListProcessingCategoriesAfterLogin() throws Exception {
        mvc.perform(get("/api/base-config/processing-categories")).andExpect(status().isUnauthorized());
        Account account = newAdministrator("category-admin-");
        try {
            mvc.perform(get("/api/base-config/processing-categories").cookie(login(account.username(), account.password())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.records").isArray())
                    .andExpect(jsonPath("$.data.total").isNumber());
        } finally {
            forget(account);
        }
    }

    @Test
    void processingCategoriesAreFilteredByKeywordAndStatus() throws Exception {
        Account account = newAdministrator("category-admin-");
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String enabled = "ZZA" + suffix;
        String disabled = "ZZB" + suffix;
        try {
            insertCategory(enabled, "过滤测试甲" + suffix, false);
            insertCategory(disabled, "过滤测试乙" + suffix, true);
            Cookie[] admin = login(account.username(), account.password());

            assertThat(codes(admin, "过滤测试", null)).containsExactly(enabled, disabled);
            assertThat(codes(admin, enabled, null)).containsExactly(enabled);
            assertThat(codes(admin, "过滤测试", true)).containsExactly(disabled);
            assertThat(codes(admin, "过滤测试", false)).containsExactly(enabled);
            assertThat(codes(admin, "%", null)).doesNotContain(enabled, disabled);
        } finally {
            forgetCategory(enabled, disabled);
            forget(account);
        }
    }

    @Test
    void processingCategoryCodesMustBeUnique() throws Exception {
        Account account = newAdministrator("category-admin-");
        String code = "ZZC" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        try {
            Cookie[] admin = login(account.username(), account.password());
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(code, "新增测试", true, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(code, "重复代码", false, true))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("加工类别代码已存在"));

            JsonNode record = category(admin, code);
            assertThat(record.path("description").asText()).isEqualTo("新增测试");
            assertThat(record.path("systemDefined").asBoolean()).isTrue();
            assertThat(record.path("specialProcess").asBoolean()).isFalse();
            assertThat(record.path("disabled").asBoolean()).isFalse();
            assertThat(record.path("updatedAt").asText()).isNotBlank();
        } finally {
            forgetCategory(code);
            forget(account);
        }
    }

    @Test
    void processingCategoryCanBeEditedDisabledAndDeleted() throws Exception {
        Account account = newAdministrator("category-admin-");
        String code = "ZZD" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String renamed = "ZZE" + code.substring(3);
        try {
            Cookie[] admin = login(account.username(), account.password());
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(code, "编辑前", false, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            long id = jdbc.sql("SELECT id FROM base_processing_category WHERE code = :code")
                    .param("code", code).query(Long.class).single();

            authenticatedRequest("PUT", "/api/base-config/processing-categories/" + id,
                    admin, categoryForm(renamed, "编辑后", true, true))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            assertThat(codes(admin, code, null)).isEmpty();
            JsonNode record = category(admin, renamed);
            assertThat(record.path("id").asLong()).isEqualTo(id);
            assertThat(record.path("description").asText()).isEqualTo("编辑后");
            assertThat(record.path("systemDefined").asBoolean()).isTrue();
            assertThat(record.path("specialProcess").asBoolean()).isTrue();
            assertThat(record.path("disabled").asBoolean()).isFalse();

            authenticatedRequest("PATCH", "/api/base-config/processing-categories/" + id + "/status",
                    admin, Map.of("disabled", true))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            assertThat(category(admin, renamed).path("disabled").asBoolean()).isTrue();

            var token = csrfFor(admin);
            mvc.perform(delete("/api/base-config/processing-categories/" + id).cookie(admin)
                            .header(token.get("headerName").asText(), token.get("token").asText()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            assertThat(codes(admin, renamed, null)).isEmpty();
        } finally {
            forgetCategory(code, renamed);
            forget(account);
        }
    }

    @Test
    void processingCategoryExportWritesTheLegacyColumnsForTheFilteredRows() throws Exception {
        Account account = newAdministrator("category-admin-");
        String code = "ZZF" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        try {
            Cookie[] admin = login(account.username(), account.password());
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(code, "导出,测试", true, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));

            List<String> lines = exportLines(admin, code, null);
            assertThat(lines).hasSize(2);
            assertThat(lines.get(0)).isEqualTo("\uFEFF代码,描述,禁止,系统定义,特殊工艺,最后修改日期");
            assertThat(lines.get(1))
                    .matches("\"" + code + "\",\"导出,测试\",否,是,否,\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}");

            long id = jdbc.sql("SELECT id FROM base_processing_category WHERE code = :code")
                    .param("code", code).query(Long.class).single();
            authenticatedRequest("PATCH", "/api/base-config/processing-categories/" + id + "/status",
                    admin, Map.of("disabled", true)).andExpect(status().isOk());
            assertThat(exportLines(admin, code, true).get(1))
                    .startsWith("\"" + code + "\",\"导出,测试\",是,是,否,");
            assertThat(exportLines(admin, code, false)).hasSize(1);
        } finally {
            forgetCategory(code);
            forget(account);
        }
    }

    private List<String> exportLines(Cookie[] admin, String keyword, Boolean disabled) throws Exception {
        var request = get("/api/base-config/processing-categories/export").param("keyword", keyword).cookie(admin);
        if (disabled != null) request.param("disabled", String.valueOf(disabled));
        var response = mvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("processing-categories.csv")))
                .andReturn().getResponse();
        return response.getContentAsString(StandardCharsets.UTF_8).lines().toList();
    }

    private ResultActions authenticatedRequest(String method, String path, Cookie[] browser, Map<String, ?> body)
            throws Exception {
        var token = csrfFor(browser);
        return mvc.perform(request(HttpMethod.valueOf(method), path).cookie(browser)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    @Test
    void processingCategoryRejectsAnotherRowsCodeOnUpdate() throws Exception {
        Account account = newAdministrator("category-admin-");
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String first = "ZZG" + suffix;
        String second = "ZZH" + suffix;
        try {
            Cookie[] admin = login(account.username(), account.password());
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(first, "保留代码", false, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            authenticatedPost("/api/base-config/processing-categories", admin, categoryForm(second, "描述保持不变", false, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
            long id = jdbc.sql("SELECT id FROM base_processing_category WHERE code = :code")
                    .param("code", second).query(Long.class).single();

            authenticatedRequest("PUT", "/api/base-config/processing-categories/" + id,
                    admin, categoryForm(first, "重复代码", true, false))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.message").value("加工类别代码已存在"));
            assertThat(category(admin, second).path("description").asText()).isEqualTo("描述保持不变");
            assertThat(codes(admin, first, null)).containsExactly(first);
        } finally {
            forgetCategory(first, second);
            forget(account);
        }
    }

    private Map<String, Object> categoryForm(String code, String description, boolean systemDefined, boolean specialProcess) {
        return Map.of("code", code, "description", description,
                "systemDefined", systemDefined, "specialProcess", specialProcess);
    }

    private JsonNode category(Cookie[] admin, String code) throws Exception {
        var response = mvc.perform(get("/api/base-config/processing-categories").param("keyword", code).cookie(admin))
                .andExpect(status().isOk()).andReturn().getResponse();
        for (JsonNode record : json.readTree(response.getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("records")) {
            if (code.equals(record.path("code").asText())) {
                return record;
            }
        }
        throw new AssertionError("加工类别 " + code + " 不存在");
    }

    private void forgetCategory(String... codes) {
        jdbc.sql("DELETE FROM base_processing_category WHERE code IN (:codes)")
                .param("codes", List.of(codes)).update();
    }

    private void insertCategory(String code, String description, boolean disabled) {
        jdbc.sql("""
                        INSERT INTO base_processing_category (code, description, disabled)
                        VALUES (:code, :description, :disabled)
                        """).param("code", code).param("description", description).param("disabled", disabled).update();
    }

    private List<String> codes(Cookie[] admin, String keyword, Boolean disabled) throws Exception {
        var request = get("/api/base-config/processing-categories").param("size", "100").cookie(admin);
        if (keyword != null) request.param("keyword", keyword);
        if (disabled != null) request.param("disabled", String.valueOf(disabled));
        var response = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse();
        List<String> codes = new ArrayList<>();
        for (JsonNode record : json.readTree(response.getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("records")) {
            codes.add(record.path("code").asText());
        }
        return codes;
    }

    private record Account(String username, String password) {
    }

    private Account newAdministrator(String prefix) {
        String username = prefix + UUID.randomUUID();
        String password = UUID.randomUUID().toString();
        jdbc.sql("""
                        INSERT INTO erp_user (username, display_name, password_hash, administrator)
                        VALUES (:username, :username, :hash, TRUE)
                        """).param("username", username).param("hash", passwords.encode(password)).update();
        return new Account(username, password);
    }

    private void forget(Account account) {
        jdbc.sql("DELETE FROM erp_user WHERE username = :username").param("username", account.username()).update();
        jdbc.sql("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = :username")
                .param("username", account.username()).update();
    }

    private ResultActions authenticatedPost(String path, Cookie[] browser, Map<String, ?> body) throws Exception {
        var token = csrfFor(browser);
        return mvc.perform(post(path).cookie(browser)
                .header(token.get("headerName").asText(), token.get("token").asText())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
    }

    private JsonNode csrfFor(Cookie[] browser) throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf").cookie(browser)).andExpect(status().isOk()).andReturn().getResponse();
        return json.readTree(csrf.getContentAsString()).get("data");
    }

    private Cookie[] login(String username, String password) throws Exception {
        var csrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        var token = json.readTree(csrf.getContentAsString()).get("data");
        Cookie browser = csrf.getCookie("ERP_SESSION");
        assertThat(browser).isNotNull();
        var response = mvc.perform(post("/api/auth/login").cookie(browser)
                        .header(token.get("headerName").asText(), token.get("token").asText())
                        .param("username", username).param("password", password))
                .andExpect(status().isNoContent()).andReturn().getResponse();
        Cookie session = response.getCookie("ERP_SESSION");
        Cookie device = response.getCookie("ERP_DEVICE");
        assertThat(session).isNotNull();
        assertThat(device).isNotNull();
        return new Cookie[] {session, device};
    }
}
