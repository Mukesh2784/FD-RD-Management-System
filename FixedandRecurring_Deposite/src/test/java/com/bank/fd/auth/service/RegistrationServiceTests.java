package com.bank.fd.auth.service;

import com.bank.fd.auth.dto.AuthDtos.RegisterRequest;
import com.bank.fd.auth.entity.Role;
import com.bank.fd.auth.entity.User;
import com.bank.fd.auth.exception.ApiException;
import com.bank.fd.auth.repository.RoleRepository;
import com.bank.fd.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrationServiceTests {
    @Test
    void localRoleSelectionAssignsAndReturnsMultipleAuthorities() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        AuditService audit = mock(AuditService.class);
        Role rateMaker = new Role();
        rateMaker.setRoleName("ROLE_RATE_MAKER");
        Role auditor = new Role();
        auditor.setRoleName("ROLE_AUDITOR");
        when(users.findByEmail("maker@example.test")).thenReturn(Optional.empty());
        when(roles.findByRoleName("ROLE_RATE_MAKER")).thenReturn(Optional.of(rateMaker));
        when(roles.findByRoleName("ROLE_AUDITOR")).thenReturn(Optional.of(auditor));
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        RegistrationService service = new RegistrationService(
                users, roles, new BCryptPasswordEncoder(), audit, true);
        var profile = service.register(new RegisterRequest(
                "Rate Maker", "maker@example.test", "ValidPassword1!",
                List.of("Rate Maker", "ROLE_AUDITOR")), "127.0.0.1");

        assertEquals(List.of("ROLE_AUDITOR", "ROLE_RATE_MAKER"), profile.roles());
        org.mockito.ArgumentCaptor<User> userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        org.mockito.Mockito.verify(users).saveAndFlush(userCaptor.capture());
        assertEquals(2, userCaptor.getValue().getRoles().size());
    }

    @Test
    void localRoleSelectionRejectsAnEmptySelection() {
        RegistrationService service = new RegistrationService(
                mock(UserRepository.class), mock(RoleRepository.class), new BCryptPasswordEncoder(), mock(AuditService.class), true);

        var exception = org.junit.jupiter.api.Assertions.assertThrows(
                com.bank.fd.auth.exception.ApiException.class,
                () -> service.register(new RegisterRequest(
                        "Customer", "customer@example.test", "ValidPassword1!", List.of()), "127.0.0.1"));

        assertEquals("Select at least one role", exception.getMessage());
    }

    @Test
    void regularRegistrationRejectsPrivilegedRoleSelectionWithoutSavingAccount() {
        UserRepository users = mock(UserRepository.class);
        RegistrationService service = new RegistrationService(
                users, mock(RoleRepository.class), new BCryptPasswordEncoder(), mock(AuditService.class), false);

        ApiException exception = assertThrows(ApiException.class, () -> service.register(new RegisterRequest(
                "Rate Maker", "maker@example.test", "ValidPassword1!", List.of("ROLE_ADMIN")), "127.0.0.1"));

        assertEquals("ROLE_SELECTION_DISABLED", exception.code());
        verify(users, never()).saveAndFlush(any(User.class));
    }

    @Test
    void regularRegistrationAcceptsCustomerRoleSelection() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        Role customer = new Role();
        customer.setRoleName("ROLE_CUSTOMER");
        when(users.findByEmail("maker@example.test")).thenReturn(Optional.empty());
        when(roles.findByRoleName("ROLE_CUSTOMER")).thenReturn(Optional.of(customer));
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        RegistrationService service = new RegistrationService(
                users, roles, new BCryptPasswordEncoder(), mock(AuditService.class), false);
        var profile = service.register(new RegisterRequest(
                "Customer", "maker@example.test", "ValidPassword1!", List.of("CUSTOMER")), "127.0.0.1");

        assertEquals(List.of("ROLE_CUSTOMER"), profile.roles());
    }
}
