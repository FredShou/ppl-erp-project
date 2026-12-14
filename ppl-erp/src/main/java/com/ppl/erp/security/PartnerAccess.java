package com.ppl.erp.security;

import com.ppl.erp.entity.PartnerKind;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public record PartnerAccess(Set<String> permissions) {

    public static PartnerAccess of(Authentication authentication) {
        return new PartnerAccess(authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toUnmodifiableSet()));
    }

    public static List<Permissions.Module> modules() {
        return Arrays.stream(PartnerKind.values())
                .map(kind -> new Permissions.Module(kind.module(), kind.label())).toList();
    }

    public List<PartnerKind> readableKinds() {
        return Arrays.stream(PartnerKind.values())
                .filter(this::canRead).toList();
    }

    public boolean canRead(PartnerKind kind) {
        return Permissions.allows(permissions, kind.module() + ":read", kind.module() + ":write");
    }

    public boolean canWrite(PartnerKind kind) {
        return Permissions.allows(permissions, kind.module() + ":write");
    }

    public void requireWrite(PartnerKind kind) {
        if (!canWrite(kind)) {
            throw new AccessDeniedException("无权维护此身份");
        }
    }
}
