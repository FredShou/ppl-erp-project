package com.ppl.erp.security;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

public final class ErpPrincipal implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final long id;
    private final String username;
    private final long credentialVersion;
    private final boolean locked;
    private transient String password;

    public ErpPrincipal(long id, String username, long credentialVersion, boolean locked, String password) {
        this.id = id;
        this.username = username;
        this.credentialVersion = credentialVersion;
        this.locked = locked;
        this.password = password;
    }

    public long id() {
        return id;
    }

    public long credentialVersion() {
        return credentialVersion;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public boolean isAccountNonLocked() {
        return !locked;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of();
    }

    @Override
    public void eraseCredentials() {
        password = null;
    }
}
