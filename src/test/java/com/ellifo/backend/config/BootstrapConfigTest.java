package com.ellifo.backend.config;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ellifo.backend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

class BootstrapConfigTest {
  @Test
  void disabledBootstrapIgnoresPartialLocalCredentials() throws Exception {
    UserRepository repository = mock(UserRepository.class);
    PasswordEncoder encoder = mock(PasswordEncoder.class);

    new BootstrapConfig()
        .bootstrapUser(repository, encoder, "", "configured-but-disabled", false)
        .run(new DefaultApplicationArguments(new String[0]));

    verifyNoInteractions(repository, encoder);
  }
}
