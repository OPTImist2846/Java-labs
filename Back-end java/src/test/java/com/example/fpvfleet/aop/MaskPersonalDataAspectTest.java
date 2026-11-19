package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.dto.DroneDto;
import com.example.fpvfleet.dto.PilotDto;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class MaskPersonalDataAspectTest {

    private static final MaskPersonalData UNLESS_ADMIN = maskUnless("ADMIN");

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private AuthenticatedUser authenticatedUser;

    private MaskPersonalDataAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new MaskPersonalDataAspect(authenticatedUser);
    }

    @Test
    void mask_adminCaller_returnsOriginalObjectUntouched() throws Throwable {
        PilotDto pilot = pilot(1L, "ace@fpv.local");
        given(joinPoint.proceed()).willReturn(pilot);
        given(authenticatedUser.hasRole("ADMIN")).willReturn(true);

        Object result = aspect.mask(joinPoint, UNLESS_ADMIN);

        assertThat(result).isSameAs(pilot);
        assertThat(pilot.getEmail()).isEqualTo("ace@fpv.local");
    }

    @Test
    void mask_nonAdminCaller_returnsMaskedCopyAndKeepsOriginal() throws Throwable {
        PilotDto pilot = pilot(1L, "ace@fpv.local");
        given(joinPoint.proceed()).willReturn(pilot);
        given(authenticatedUser.hasRole("ADMIN")).willReturn(false);

        Object result = aspect.mask(joinPoint, UNLESS_ADMIN);

        assertThat(result).isNotSameAs(pilot).isInstanceOf(PilotDto.class);
        PilotDto masked = (PilotDto) result;
        assertThat(masked.getEmail()).isEqualTo("a***@fpv.local");
        assertThat(masked.getId()).isEqualTo(1L);
        assertThat(masked.getUsername()).isEqualTo("ace");
        assertThat(pilot.getEmail()).isEqualTo("ace@fpv.local");
    }

    @Test
    void mask_nonAdminCallerWithList_masksEveryElement() throws Throwable {
        given(joinPoint.proceed()).willReturn(List.of(pilot(1L, "ace@fpv.local"), pilot(2L, "rookie@fpv.local")));
        given(authenticatedUser.hasRole("ADMIN")).willReturn(false);

        Object result = aspect.mask(joinPoint, UNLESS_ADMIN);

        assertThat((List<?>) result).extracting(p -> ((PilotDto) p).getEmail())
                .containsExactly("a***@fpv.local", "r***@fpv.local");
    }

    @Test
    void mask_listWithNonMaskableAndNullElements_leavesThemAsIs() throws Throwable {
        DroneDto drone = new DroneDto();
        given(joinPoint.proceed()).willReturn(Arrays.asList(drone, null));
        given(authenticatedUser.hasRole("ADMIN")).willReturn(false);

        Object result = aspect.mask(joinPoint, UNLESS_ADMIN);

        List<?> list = (List<?>) result;
        assertThat(list).hasSize(2);
        assertThat(list.get(0)).isSameAs(drone);
        assertThat(list.get(1)).isNull();
    }

    @Test
    void mask_nullResult_returnsNull() throws Throwable {
        given(joinPoint.proceed()).willReturn(null);
        given(authenticatedUser.hasRole("ADMIN")).willReturn(false);

        Object result = aspect.mask(joinPoint, UNLESS_ADMIN);

        assertThat(result).isNull();
    }

    @Test
    void mask_customRole_usesRoleFromAnnotation() throws Throwable {
        PilotDto pilot = pilot(1L, "ace@fpv.local");
        given(joinPoint.proceed()).willReturn(pilot);
        given(authenticatedUser.hasRole("AUDITOR")).willReturn(true);

        Object result = aspect.mask(joinPoint, maskUnless("AUDITOR"));

        assertThat(result).isSameAs(pilot);
    }

    @Test
    void mask_targetThrows_propagatesWithoutCheckingRole() throws Throwable {
        given(joinPoint.proceed()).willThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> aspect.mask(joinPoint, UNLESS_ADMIN)).isInstanceOf(IllegalStateException.class);

        then(authenticatedUser).should(never()).hasRole("ADMIN");
    }

    private static PilotDto pilot(Long id, String email) {
        PilotDto dto = new PilotDto();
        dto.setId(id);
        dto.setUsername(email.substring(0, email.indexOf('@')));
        dto.setEmail(email);
        dto.setRole("PILOT");
        return dto;
    }

    private static MaskPersonalData maskUnless(String role) {
        return new MaskPersonalData() {
            @Override
            public String unlessRole() {
                return role;
            }

            @Override
            public Class<? extends Annotation> annotationType() {
                return MaskPersonalData.class;
            }
        };
    }
}
