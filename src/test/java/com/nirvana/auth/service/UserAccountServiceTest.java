package com.nirvana.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nirvana.auth.domain.UserAccount;
import com.nirvana.auth.dto.signup.SignupCommand;
import com.nirvana.auth.repository.OutboxEventRepository;
import com.nirvana.auth.repository.ProcessedEventRepository;
import com.nirvana.auth.repository.UserAccountRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.json.JsonMapper;

class UserAccountServiceTest {
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final OutboxEventRepository outbox = mock(OutboxEventRepository.class);
    private final UserAccountService service = new UserAccountService(accounts, outbox,
            mock(ProcessedEventRepository.class), JsonMapper.builder().build(), new BCryptPasswordEncoder(4));

    @Test
    void storesSelectedGender() {
        assertThat(registeredAccount(UserAccount.Gender.FEMALE).getGender()).isEqualTo(UserAccount.Gender.FEMALE);
    }

    @Test
    void storesNullWhenGenderIsOmitted() {
        assertThat(registeredAccount(null).getGender()).isNull();
    }

    private UserAccount registeredAccount(UserAccount.Gender gender) {
        service.register(new SignupCommand("user@example.com", "Password1!", "01012345678", gender,
                "홍길동", "KR", UUID.randomUUID()));
        var saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(accounts).save(saved.capture());
        return saved.getValue();
    }
}
