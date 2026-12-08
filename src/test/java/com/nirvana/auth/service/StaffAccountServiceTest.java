package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.OperatorAccount;
import com.nirvana.auth.dto.staff.CreateStaffAccountCommand;
import com.nirvana.auth.exception.BusinessException;
import com.nirvana.auth.exception.ErrorCode;
import com.nirvana.auth.repository.OperatorAccountRepository;
import com.nirvana.auth.repository.StaffCreationRedisRepository;
import com.nirvana.auth.repository.StaffCreationRedisRepository.Reservation;
import com.nirvana.auth.service.OperatorMembershipGateway.Membership;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

class StaffAccountServiceTest {
    private static final String KEY = "staff-request-1";
    private static final String EMAIL = "staff@example.invalid";
    private static final String PASSWORD = "Example123!";
    private static final String TEMPLE = UUID.randomUUID().toString();
    private static final String OWNER = UUID.randomUUID().toString();
    private static final String STAFF = UUID.randomUUID().toString();

    private final OperatorAccountRepository accounts = mock(OperatorAccountRepository.class);
    private final StaffCreationRedisRepository creations = mock(StaffCreationRedisRepository.class);
    private final OperatorMembershipGateway memberships = mock(OperatorMembershipGateway.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final SessionService sessions = mock(SessionService.class);
    private final StaffAccountService service = new StaffAccountService(accounts, creations, memberships,
            passwordEncoder, sessions, mock(PlatformTransactionManager.class));

    @Test
    void createsActiveAccountWithReservedUuidAndNormalizedEmail() {
        when(creations.reserve(anyString(), any())).thenAnswer(call -> call.getArgument(1));
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> call.getArgument(0));

        var result = service.create(new CreateStaffAccountCommand(KEY, " Staff@Example.invalid ", PASSWORD, "김직원"));

        assertThat(result.status()).isEqualTo(OperatorAccount.Status.ACTIVE);
        verify(accounts).saveAndFlush(org.mockito.ArgumentMatchers.<OperatorAccount>argThat(account ->
                "김직원".equals(account.getName()) && account.getRequiredTermsAgreedAt() == null));
        verify(creations).reserve(KEY, new Reservation(result.operatorUuid(), EMAIL));
    }

    @Test
    void returnsSameAccountWhenRetriedWithSameKey() {
        var reservation = new Reservation(STAFF, EMAIL);
        when(creations.reserve(anyString(), any())).thenReturn(reservation);
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(OperatorAccount.staff(STAFF, EMAIL, "hash", "김직원")));

        var result = service.create(new CreateStaffAccountCommand(KEY, EMAIL, PASSWORD, "김직원"));

        assertThat(result.operatorUuid()).isEqualTo(STAFF);
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void createsReservedAccountWhenEarlierAttemptFailedBeforeSaving() {
        when(creations.reserve(anyString(), any())).thenReturn(new Reservation(STAFF, EMAIL));
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(accounts.saveAndFlush(any(OperatorAccount.class))).thenAnswer(call -> call.getArgument(0));

        assertThat(service.create(new CreateStaffAccountCommand(KEY, EMAIL, PASSWORD, "김직원")).operatorUuid()).isEqualTo(STAFF);
    }

    @Test
    void rejectsSameKeyWithDifferentEmail() {
        when(creations.reserve(anyString(), any())).thenReturn(new Reservation(STAFF, "other@example.invalid"));

        assertError(() -> service.create(new CreateStaffAccountCommand(KEY, EMAIL, PASSWORD, "김직원")),
                ErrorCode.IDEMPOTENCY_CONFLICT);
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void rejectsEmailOfAnotherOperator() {
        when(creations.reserve(anyString(), any())).thenAnswer(call -> call.getArgument(1));
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(OperatorAccount.pendingApproval(EMAIL, "hash", "김담당", java.time.LocalDateTime.of(2026, 12, 8, 0, 0))));

        assertError(() -> service.create(new CreateStaffAccountCommand(KEY, EMAIL, PASSWORD, "김직원")),
                ErrorCode.EMAIL_ALREADY_USED);
        verify(accounts, never()).saveAndFlush(any());
    }

    @Test
    void rejectsEmailSavedConcurrentlyByAnotherRequest() {
        when(creations.reserve(anyString(), any())).thenAnswer(call -> call.getArgument(1));
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(OperatorAccount.staff(UUID.randomUUID().toString(), EMAIL, "hash", "김직원")));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(accounts.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertError(() -> service.create(new CreateStaffAccountCommand(KEY, EMAIL, PASSWORD, "김직원")),
                ErrorCode.EMAIL_ALREADY_USED);
    }

    @Test
    void rejectsBlankOrLongIdempotencyKey() {
        assertError(() -> service.create(new CreateStaffAccountCommand(" ", EMAIL, PASSWORD, "김직원")),
                ErrorCode.VALIDATION_FAILED);
        assertError(() -> service.create(new CreateStaffAccountCommand("k".repeat(101), EMAIL, PASSWORD, "김직원")),
                ErrorCode.VALIDATION_FAILED);
        verify(creations, never()).reserve(any(), any());
    }

    @Test
    void deletesAccountAndRevokesSessions() {
        when(accounts.deleteByUuid(STAFF)).thenReturn(1);

        service.delete(STAFF);

        verify(sessions).revokeAllSessions(STAFF);
    }

    @Test
    void reportsMissingAccountOnDelete() {
        when(accounts.deleteByUuid(STAFF)).thenReturn(0);

        assertError(() -> service.delete(STAFF), ErrorCode.OPERATOR_NOT_FOUND);
        verify(sessions, never()).revokeAllSessions(any());
    }

    @Test
    void ownerResetsStaffPasswordAndRevokesStaffSessions() {
        var staff = OperatorAccount.staff(STAFF, EMAIL, "old-hash", "김직원");
        givenMemberships(new Membership(OWNER, TEMPLE, "OWNER"), new Membership(STAFF, TEMPLE, "TRAINEE"));
        when(accounts.existsByUuid(STAFF)).thenReturn(true);
        when(accounts.findByUuidForUpdate(STAFF)).thenReturn(Optional.of(staff));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("new-hash");

        service.resetPassword(OWNER, STAFF, PASSWORD);

        assertThat(staff.passwordHash()).contains("new-hash");
        verify(sessions).revokeAllSessions(STAFF);
    }

    @Test
    void keepsPasswordWhenSessionsCannotBeRevoked() {
        var staff = OperatorAccount.staff(STAFF, EMAIL, "old-hash", "김직원");
        givenMemberships(new Membership(OWNER, TEMPLE, "OWNER"), new Membership(STAFF, TEMPLE, "STAFF"));
        when(accounts.existsByUuid(STAFF)).thenReturn(true);
        when(accounts.findByUuidForUpdate(STAFF)).thenReturn(Optional.of(staff));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("new-hash");
        when(sessions.revokeAllSessions(STAFF)).thenThrow(new BusinessException(ErrorCode.SERVICE_UNAVAILABLE));

        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.SERVICE_UNAVAILABLE);
        assertThat(staff.passwordHash()).contains("old-hash");
    }

    @Test
    void forbidsCallerWhoIsNotTempleOwner() {
        givenMemberships(new Membership(OWNER, TEMPLE, "MANAGER"), new Membership(STAFF, TEMPLE, "STAFF"));
        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.FORBIDDEN);

        when(memberships.find(OWNER)).thenReturn(Optional.empty());
        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.FORBIDDEN);
        verify(accounts, never()).existsByUuid(any());
    }

    @Test
    void forbidsStaffOfAnotherTempleOrOwnerTarget() {
        when(accounts.existsByUuid(STAFF)).thenReturn(true);
        givenMemberships(new Membership(OWNER, TEMPLE, "OWNER"),
                new Membership(STAFF, UUID.randomUUID().toString(), "STAFF"));
        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.FORBIDDEN);

        givenMemberships(new Membership(OWNER, TEMPLE, "OWNER"), new Membership(STAFF, TEMPLE, "OWNER"));
        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.FORBIDDEN);

        assertError(() -> service.resetPassword(OWNER, OWNER, PASSWORD), ErrorCode.FORBIDDEN);
        verify(accounts, never()).findByUuidForUpdate(any());
    }

    @Test
    void reportsDeletedStaffAccount() {
        when(memberships.find(OWNER)).thenReturn(Optional.of(new Membership(OWNER, TEMPLE, "OWNER")));
        when(accounts.existsByUuid(STAFF)).thenReturn(false);

        assertError(() -> service.resetPassword(OWNER, STAFF, PASSWORD), ErrorCode.OPERATOR_NOT_FOUND);
        verify(memberships, never()).find(STAFF);
    }

    private void givenMemberships(Membership owner, Membership staff) {
        when(memberships.find(OWNER)).thenReturn(Optional.of(owner));
        when(memberships.find(STAFF)).thenReturn(Optional.of(staff));
    }

    private static void assertError(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(BusinessException.class,
                exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
    }
}
