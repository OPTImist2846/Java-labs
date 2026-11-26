package com.example.fpvfleet.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class CurrentAuditorTest {

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedUser_isAuditor() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "admin", "n/a", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));

        assertThat(CurrentAuditor.resolve()).isEqualTo("admin");
        assertThat(new AuditingConfig().securityAuditorAware().getCurrentAuditor()).contains("admin");
    }

    @Test
    void missingAnonymousOrUnauthenticatedUser_fallsBackToSystem() {
        assertThat(CurrentAuditor.resolve()).isEqualTo(CurrentAuditor.SYSTEM);

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertThat(CurrentAuditor.resolve()).isEqualTo(CurrentAuditor.SYSTEM);

        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.unauthenticated("guest", "n/a"));
        assertThat(CurrentAuditor.resolve()).isEqualTo(CurrentAuditor.SYSTEM);
    }

    @Test
    void dateTimeProvider_usesApplicationClock() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-26T20:00:00Z"), ZoneOffset.UTC);

        assertThat(new AuditingConfig().auditingDateTimeProvider(clock).getNow())
                .contains(LocalDateTime.of(2026, 11, 26, 20, 0));
    }

    @Test
    void revisionListener_storesCurrentUser() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "pilot", "n/a", AuthorityUtils.createAuthorityList("ROLE_PILOT")));
        FleetRevision revision = new FleetRevision();

        new FleetRevisionListener().newRevision(revision);

        assertThat(revision.getUsername()).isEqualTo("pilot");
    }
}
