package com.docchat.demo.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.Collection;
import java.util.Map;

/**
 * OidcUser 래퍼 클래스.
 * getName()이 DocChat의 username을 반환하도록 하여,
 * 기존 컨트롤러에서 principal.getName()이 일관되게 동작하도록 함.
 */
public class CustomOAuth2User implements OidcUser {

    private final OidcUser delegate;
    private final String username;

    public CustomOAuth2User(OidcUser delegate, String username) {
        this.delegate = delegate;
        this.username = username;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return delegate.getAttributes();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return delegate.getAuthorities();
    }

    @Override
    public String getName() {
        return this.username;
    }

    @Override
    public Map<String, Object> getClaims() {
        return delegate.getClaims();
    }

    @Override
    public OidcUserInfo getUserInfo() {
        return delegate.getUserInfo();
    }

    @Override
    public OidcIdToken getIdToken() {
        return delegate.getIdToken();
    }
}
