package com.amazon.mvp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
@DisplayName("Production administrator bootstrap tests")
class ProductionAdminBootstrapRunnerTest {

    private static final String STRONG_PASSWORD = "FirstAdmin#Password2026";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("should create a hashed enabled MFA administrator when no admin exists")
    void shouldProvisionFirstAdmin() {
        given(userRepository.countByRoleAndEnabled(Role.ADMIN, true)).willReturn(0L);
        given(userRepository.existsByEmailIgnoreCase("owner@example.test")).willReturn(false);
        given(passwordEncoder.encode(STRONG_PASSWORD)).willReturn("bcrypt-hash");
        given(userRepository.save(any(User.class))).willAnswer(invocation -> invocation.getArgument(0));
        ProductionAdminBootstrapRunner runner = new ProductionAdminBootstrapRunner(
                userRepository, passwordEncoder, "Owner@Example.Test", STRONG_PASSWORD, "Store Owner");

        runner.run(new DefaultApplicationArguments(new String[0]));

        ArgumentCaptor<User> created = ArgumentCaptor.forClass(User.class);
        then(userRepository).should().save(created.capture());
        assertThat(created.getValue().getEmail()).isEqualTo("owner@example.test");
        assertThat(created.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(created.getValue().isEnabled()).isTrue();
        assertThat(created.getValue().isTwoFactorEnabled()).isTrue();
        assertThat(created.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
    }

    @Test
    @DisplayName("should fail startup rather than run production without an enabled administrator")
    void shouldFailWhenBootstrapCredentialsAreMissing() {
        given(userRepository.countByRoleAndEnabled(Role.ADMIN, true)).willReturn(0L);
        ProductionAdminBootstrapRunner runner = new ProductionAdminBootstrapRunner(
                userRepository, passwordEncoder, "", "", "Store Administrator");

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_ADMIN_EMAIL");
        then(userRepository).should().countByRoleAndEnabled(Role.ADMIN, true);
        then(userRepository).shouldHaveNoMoreInteractions();
    }

    @Test
    @DisplayName("should reject weak bootstrap passwords and published demo identities")
    void shouldRejectWeakCredentialsAndDemoIdentity() {
        given(userRepository.countByRoleAndEnabled(Role.ADMIN, true)).willReturn(0L);
        ProductionAdminBootstrapRunner weak = new ProductionAdminBootstrapRunner(
                userRepository, passwordEncoder, "owner@example.test", "short", "Store Administrator");
        assertThatThrownBy(() -> weak.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 16 characters");

        ProductionAdminBootstrapRunner demo = new ProductionAdminBootstrapRunner(
                userRepository, passwordEncoder, "admin@amazonmvp.com", STRONG_PASSWORD, "Store Administrator");
        assertThatThrownBy(() -> demo.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-demo administrator email");
    }

    @Test
    @DisplayName("should leave an existing enabled administrator unchanged")
    void shouldNotRotateAnExistingAdministratorAtStartup() {
        given(userRepository.countByRoleAndEnabled(Role.ADMIN, true)).willReturn(1L);
        ProductionAdminBootstrapRunner runner = new ProductionAdminBootstrapRunner(
                userRepository, passwordEncoder, "owner@example.test", STRONG_PASSWORD, "Store Administrator");

        runner.run(new DefaultApplicationArguments(new String[0]));

        then(userRepository).should().countByRoleAndEnabled(Role.ADMIN, true);
        then(userRepository).shouldHaveNoMoreInteractions();
        then(passwordEncoder).shouldHaveNoInteractions();
    }
}
