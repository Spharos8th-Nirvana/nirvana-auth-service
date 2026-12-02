package com.nirvana.auth.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.repository.MarketingConsentRepository;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

class UserAccountActivationTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final ProcessedEventRepository processedEvents = mock(ProcessedEventRepository.class);
    private final UserAccountService service = new UserAccountService(accounts,
            mock(MarketingConsentRepository.class), mock(OutboxEventRepository.class),
            processedEvents, JsonMapper.builder().build(), mock(PasswordEncoder.class));
    private final UUID eventId = UUID.randomUUID();
    private final UUID userUuid = UUID.randomUUID();

    @Test
    void recordsEventAndActivatesOnFirstDelivery() {
        when(processedEvents.markProcessed(eq(eventId.toString()), eq("ProfileCreated"), any())).thenReturn(1);

        service.activateRegistration(eventId, userUuid);

        verify(accounts).updateStatus(userUuid.toString(), UserAccount.Status.PENDING_REGISTRATION,
                UserAccount.Status.ACTIVE);
    }

    @Test
    void ignoresAlreadyProcessedEvent() {
        when(processedEvents.markProcessed(eq(eventId.toString()), eq("ProfileCreated"), any())).thenReturn(0);

        service.activateRegistration(eventId, userUuid);

        verify(accounts, never()).updateStatus(anyString(), any(), any());
    }

    @Test
    void activatesLegacyEventWithoutEventId() {
        service.activateRegistration(null, userUuid);

        verifyNoInteractions(processedEvents);
        verify(accounts).updateStatus(userUuid.toString(), UserAccount.Status.PENDING_REGISTRATION,
                UserAccount.Status.ACTIVE);
    }
}
