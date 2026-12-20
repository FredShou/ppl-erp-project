package com.ppl.erp.security;

import com.ppl.erp.common.R;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/security")
public class SecurityAdminController {

    private final AccountAdmin users;
    private final PermissionAdmin permissions;
    private final SessionAdmin sessions;

    @GetMapping("/modules")
    public R<List<ModuleView>> modules() {
        return R.ok(Permissions.MODULES.stream()
                .map(module -> new ModuleView(module.key(), module.label(), module.read(), module.write())).toList());
    }

    @GetMapping("/users")
    public R<AccountAdmin.UserPage> users(@RequestParam(defaultValue = "") @Size(max = 120) String keyword,
                                         @RequestParam(defaultValue = "1") @Min(1) int page,
                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(users.list(keyword, page, size));
    }

    @GetMapping("/users/{id}")
    public R<AccountAdmin.UserDetails> user(@PathVariable long id) {
        return R.ok(users.details(id));
    }

    @PostMapping("/users")
    public R<Long> createUser(@Valid @RequestBody AccountAdmin.UserForm form,
                              @AuthenticationPrincipal ErpPrincipal principal) {
        return R.ok(users.create(form, principal.id()));
    }

    @PutMapping("/users/{id}")
    public R<Void> updateUser(@PathVariable long id, @Valid @RequestBody AccountAdmin.UserForm form,
                               @AuthenticationPrincipal ErpPrincipal principal) {
        users.update(id, form, principal.id());
        return R.ok();
    }

    @PostMapping("/users/{id}/reset-password")
    public R<Void> resetPassword(@PathVariable long id, @AuthenticationPrincipal ErpPrincipal principal) {
        users.resetPassword(id, principal.id());
        return R.ok();
    }

    @DeleteMapping("/users/{id}")
    public R<Void> deleteUser(@PathVariable long id, @AuthenticationPrincipal ErpPrincipal principal) {
        users.delete(id, principal.id());
        return R.ok();
    }

    @GetMapping("/roles")
    public R<List<PermissionAdmin.NamedEntry>> roles() {
        return R.ok(permissions.roles());
    }

    @GetMapping("/roles/{id}")
    public R<PermissionAdmin.RoleDetails> role(@PathVariable long id) {
        return R.ok(permissions.role(id));
    }

    @PostMapping("/roles")
    public R<Long> createRole(@Valid @RequestBody PermissionAdmin.RoleForm form) {
        return R.ok(permissions.saveRole(null, form));
    }

    @PutMapping("/roles/{id}")
    public R<Long> updateRole(@PathVariable long id, @Valid @RequestBody PermissionAdmin.RoleForm form) {
        return R.ok(permissions.saveRole(id, form));
    }

    @DeleteMapping("/roles/{id}")
    public R<Void> deleteRole(@PathVariable long id) {
        permissions.deleteRole(id);
        return R.ok();
    }

    @GetMapping("/sales-groups")
    public R<List<PermissionAdmin.SalesGroupOption>> salesGroups() {
        return R.ok(permissions.salesGroups());
    }

    @GetMapping("/groups")
    public R<List<PermissionAdmin.NamedEntry>> groups() {
        return R.ok(permissions.groups());
    }

    @GetMapping("/groups/{id}")
    public R<PermissionAdmin.GroupDetails> group(@PathVariable long id) {
        return R.ok(permissions.group(id));
    }

    @PostMapping("/groups")
    public R<Long> createGroup(@Valid @RequestBody PermissionAdmin.GroupForm form) {
        return R.ok(permissions.saveGroup(null, form));
    }

    @PutMapping("/groups/{id}")
    public R<Long> updateGroup(@PathVariable long id, @Valid @RequestBody PermissionAdmin.GroupForm form) {
        return R.ok(permissions.saveGroup(id, form));
    }

    @DeleteMapping("/groups/{id}")
    public R<Void> deleteGroup(@PathVariable long id) {
        permissions.deleteGroup(id);
        return R.ok();
    }

    @GetMapping("/sessions")
    public R<SessionAdmin.SessionPage> sessions(HttpSession session,
                                               @RequestParam(defaultValue = "1") @Min(1) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return R.ok(sessions.list(session.getId(), page, size));
    }

    @DeleteMapping("/sessions/{id}")
    public R<Void> revokeSession(@PathVariable String id, HttpSession session) {
        sessions.revoke(id, session.getId());
        return R.ok();
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public R<Void> duplicate() {
        return R.fail("用户名、配置名称或条目已存在");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public R<Void> invalidReference() {
        return R.fail("配置仍被用户使用，或关联项已变更，请刷新并检查关联设置");
    }

    public record ModuleView(String key, String label, String read, String write) {
    }
}
