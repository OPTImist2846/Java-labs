package com.example.fpvfleet.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticatedUserTest {

    private final AuthenticatedUser authenticatedUser = new AuthenticatedUser();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void username_authenticatedUser_returnsName() {
        authenticate(new TestingAuthenticationToken("admin", "n/a", "ROLE_ADMIN"));

        assertThat(authenticatedUser.username()).isEqualTo("admin");
    }

    @Test
    void username_noAuthentication_returnsAnonymous() {
        assertThat(authenticatedUser.username()).isEqualTo(AuthenticatedUser.ANONYMOUS);
    }

    @Test
    void username_anonymousToken_returnsAnonymous() {
        authenticate(new AnonymousAuthenticationToken("key", "anonymousUser",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThat(authenticatedUser.username()).isEqualTo(AuthenticatedUser.ANONYMOUS);
        assertThat(authenticatedUser.hasRole("ANONYMOUS")).isFalse();
    }

    @Test
    void hasRole_userWithRole_returnsTrueOnlyForThatRole() {
        authenticate(new TestingAuthenticationToken("pilot", "n/a", "ROLE_PILOT", "SCOPE_openid"));

        assertThat(authenticatedUser.hasRole("PILOT")).isTrue();
        assertThat(authenticatedUser.hasRole("ADMIN")).isFalse();
        assertThat(authenticatedUser.hasRole("openid")).isFalse();
    }

    @Test
    void hasRole_unauthenticatedToken_returnsFalse() {
        TestingAuthenticationToken token = new TestingAuthenticationToken("pilot", "n/a", "ROLE_PILOT");
        token.setAuthenticated(false);
        authenticate(token);

        assertThat(authenticatedUser.hasRole("PILOT")).isFalse();
    }

    private static void authenticate(org.springframework.security.core.Authentication authentication) {
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
