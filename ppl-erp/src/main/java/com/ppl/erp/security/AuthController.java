package com.ppl.erp.security;

import com.ppl.erp.common.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {

    private final AccountAdmin users;

    @GetMapping("/csrf")
    public R<CsrfToken> csrf(CsrfToken token) {
        return R.ok(token);
    }

    @GetMapping("/me")
    public R<Identity> me(@RequestAttribute(AccountSessionFilter.ACCOUNT_ATTRIBUTE) AccountDirectory.Account account,
                          Authentication authentication) {
        var permissions = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
        return R.ok(new Identity(account.id(), account.username(), account.displayName(), account.passwordChangeRequired(), permissions));
    }

    @PostMapping("/password")
    public R<Void> changePassword(@AuthenticationPrincipal ErpPrincipal principal, @Valid @RequestBody PasswordForm form,
                                   HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
        users.changePassword(principal, request.getSession(false).getId(), form.currentPassword(), form.newPassword());
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return R.ok();
    }

    public record Identity(long id, String username, String displayName, boolean passwordChangeRequired, List<String> permissions) {
    }

    public record PasswordForm(@Size(max = 128) String currentPassword,
                               @NotBlank @Size(max = 128) String newPassword) {
    }
}
