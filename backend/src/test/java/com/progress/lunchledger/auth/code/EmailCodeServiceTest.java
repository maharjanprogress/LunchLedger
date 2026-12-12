package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.auth.AccountService;
import com.progress.lunchledger.auth.AuthDtos.CodeSentResponse;
import com.progress.lunchledger.auth.AuthDtos.ForgotPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.RegisterRequest;
import com.progress.lunchledger.auth.AuthDtos.ResendCodeRequest;
import com.progress.lunchledger.auth.AuthDtos.ResetPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.VerifyRegistrationRequest;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EmailCodeServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T06:00:00Z");
    private static final String EMAIL = "asha@gmail.com";

    private final EmailCodeRepository codes = mock(EmailCodeRepository.class);
    private final AccountService accounts = mock(AccountService.class);
    private final CodeEmails emails = mock(CodeEmails.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AppProperties props = new AppProperties("Asia/Kathmandu", "https://lunch.progress.com.np",
            null, new AppProperties.Jwt("test-secret", 72), null, null, null,
            new AppProperties.EmailCodes(Duration.ofMinutes(10), 5, Duration.ofSeconds(60), 5), null, null);
    private final CodeHasher hasher = new CodeHasher(props);
    private final EmailCodeService service = new EmailCodeService(codes, accounts, hasher, emails, passwordEncoder,
            props, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void noCodesSentYet() {
        when(codes.lastSentAt(anyString())).thenReturn(Optional.empty());
        when(codes.countSentSince(anyString(), any())).thenReturn(0L);
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "hashed:" + inv.getArgument(0));
    }

    private EmailCode registerCode(String code, Instant createdAt) {
        EmailCode c = new EmailCode();
        c.setPurpose(EmailCodePurpose.REGISTER);
        c.setEmail(EMAIL);
        c.setUsername("asha");
        c.setFullName("Asha Shrestha");
        c.setPasswordHash("hashed:secret1");
        c.setCodeHash(hasher.hash(EmailCodePurpose.REGISTER, EMAIL, code));
        c.setCreatedAt(createdAt);
        c.setExpiresAt(createdAt.plus(Duration.ofMinutes(10)));
        return c;
    }

    private static User user(long id) {
        User u = new User();
        u.setId(id);
        u.setUsername("asha");
        u.setFullName("Asha Shrestha");
        u.setEmail("Asha@Gmail.com");
        return u;
    }

    private EmailCode resetCode(User user, String code) {
        EmailCode c = new EmailCode();
        c.setPurpose(EmailCodePurpose.PASSWORD_RESET);
        c.setEmail(EMAIL);
        c.setUser(user);
        c.setCodeHash(hasher.hash(EmailCodePurpose.PASSWORD_RESET, EMAIL, code));
        c.setCreatedAt(NOW.minusSeconds(120));
        c.setExpiresAt(NOW.plusSeconds(480));
        return c;
    }

    private static HttpStatus status(Throwable t) {
        return ((ApiException) t).getStatus();
    }

    @Nested
    class SignUp {

        private final RegisterRequest form = new RegisterRequest(" asha ", " Asha@Gmail.com ", " Asha Shrestha ", "secret1");

        @Test
        void startingSavesTheDetailsAndEmailsACodeButCreatesNoAccount() {
            CodeSentResponse res = service.startRegistration(form);

            verify(accounts).requireAvailable("asha", EMAIL);
            ArgumentCaptor<EmailCode> saved = ArgumentCaptor.forClass(EmailCode.class);
            verify(codes).save(saved.capture());
            EmailCode c = saved.getValue();
            assertThat(c.getPurpose()).isEqualTo(EmailCodePurpose.REGISTER);
            assertThat(c.getEmail()).isEqualTo(EMAIL);
            assertThat(c.getUsername()).isEqualTo("asha");
            assertThat(c.getFullName()).isEqualTo("Asha Shrestha");
            assertThat(c.getPasswordHash()).isEqualTo("hashed:secret1");
            assertThat(c.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(10)));

            ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
            verify(emails).sendVerification(eq(EMAIL), eq("Asha Shrestha"), code.capture(), eq(c.getExpiresAt()));
            assertThat(code.getValue()).matches("\\d{6}");
            assertThat(hasher.matches(EmailCodePurpose.REGISTER, EMAIL, code.getValue(), c.getCodeHash())).isTrue();
            // the code itself is never stored
            assertThat(c.getCodeHash()).doesNotContain(code.getValue());

            verify(codes).closeOpen(EMAIL, EmailCodePurpose.REGISTER, NOW);
            verify(accounts, never()).createUser(any(), any(), any(), any(), any());
            assertThat(res).isEqualTo(new CodeSentResponse(EMAIL, 600, 60));
        }

        @Test
        void aTakenUsernameOrEmailSendsNothing() {
            doThrow(ApiException.conflict("That username is taken")).when(accounts).requireAvailable("asha", EMAIL);

            assertThatThrownBy(() -> service.startRegistration(form)).isInstanceOf(ApiException.class);

            verify(codes, never()).save(any());
            verifyNoInteractions(emails);
        }

        @Test
        void aSecondCodeWithinTheResendWaitIsRefused() {
            when(codes.lastSentAt(EMAIL)).thenReturn(Optional.of(NOW.minusSeconds(20)));

            assertThatThrownBy(() -> service.startRegistration(form))
                    .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.TOO_MANY_REQUESTS))
                    .hasMessage("Please wait 40 seconds before asking for another code.");
            verifyNoInteractions(emails);
        }

        @Test
        void atMostFiveCodesAnHour() {
            when(codes.lastSentAt(EMAIL)).thenReturn(Optional.of(NOW.minusSeconds(300)));
            when(codes.countSentSince(EMAIL, NOW.minus(Duration.ofHours(1)))).thenReturn(5L);

            assertThatThrownBy(() -> service.startRegistration(form))
                    .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.TOO_MANY_REQUESTS))
                    .hasMessageContaining("Too many codes");
            verifyNoInteractions(emails);
        }

        @Test
        void theRightCodeCreatesTheAccount() {
            EmailCode c = registerCode("123456", NOW.minusSeconds(60));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(c));
            User created = user(9);
            when(accounts.createUser("asha", EMAIL, "Asha Shrestha", "hashed:secret1", null)).thenReturn(created);

            User u = service.completeRegistration(new VerifyRegistrationRequest("ASHA@gmail.com", "123456"));

            assertThat(u).isSameAs(created);
            assertThat(c.getClosedAt()).isEqualTo(NOW);
            verify(accounts).requireAvailable("asha", EMAIL);
        }

        @Test
        void aWrongCodeCountsATry() {
            EmailCode c = registerCode("123456", NOW.minusSeconds(60));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.completeRegistration(new VerifyRegistrationRequest(EMAIL, "654321")))
                    .hasMessage("That code isn't right. 4 tries left.");

            assertThat(c.getAttempts()).isEqualTo(1);
            assertThat(c.getClosedAt()).isNull();
            verify(accounts, never()).createUser(any(), any(), any(), any(), any());
        }

        @Test
        void theFifthWrongTryVoidsTheCode() {
            EmailCode c = registerCode("123456", NOW.minusSeconds(60));
            c.setAttempts(4);
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.completeRegistration(new VerifyRegistrationRequest(EMAIL, "000000")))
                    .hasMessage("Too many wrong tries. Ask for a new code.");
            assertThat(c.getClosedAt()).isEqualTo(NOW);

            // even the right code no longer works
            assertThatThrownBy(() -> service.completeRegistration(new VerifyRegistrationRequest(EMAIL, "123456")))
                    .hasMessageContaining("expired");
            verify(accounts, never()).createUser(any(), any(), any(), any(), any());
        }

        @Test
        void anExpiredCodeIsRefused() {
            EmailCode c = registerCode("123456", NOW.minus(Duration.ofMinutes(10)));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.completeRegistration(new VerifyRegistrationRequest(EMAIL, "123456")))
                    .hasMessage("That code has expired or a newer one was sent. Ask for a new code.");
            assertThat(c.getAttempts()).isZero();
        }

        @Test
        void aUsernameTakenMeanwhileIsReportedAndNothingIsCreated() {
            EmailCode c = registerCode("123456", NOW.minusSeconds(60));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(c));
            doThrow(ApiException.conflict("That username is taken")).when(accounts).requireAvailable("asha", EMAIL);

            assertThatThrownBy(() -> service.completeRegistration(new VerifyRegistrationRequest(EMAIL, "123456")))
                    .hasMessage("That username is taken");
            verify(accounts, never()).createUser(any(), any(), any(), any(), any());
        }

        @Test
        void resendingSendsANewCodeForTheSameDetails() {
            EmailCode old = registerCode("123456", NOW.minusSeconds(90));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.of(old));
            when(codes.lastSentAt(EMAIL)).thenReturn(Optional.of(old.getCreatedAt()));

            service.resendRegistration(new ResendCodeRequest(EMAIL));

            ArgumentCaptor<EmailCode> saved = ArgumentCaptor.forClass(EmailCode.class);
            verify(codes).save(saved.capture());
            assertThat(saved.getValue()).isNotSameAs(old);
            assertThat(saved.getValue().getUsername()).isEqualTo("asha");
            assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed:secret1");
            verify(codes).closeOpen(EMAIL, EmailCodePurpose.REGISTER, NOW);
            verify(emails).sendVerification(eq(EMAIL), eq("Asha Shrestha"), anyString(), any());
        }

        @Test
        void resendingWithoutASignUpAsksToStartAgain() {
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.REGISTER)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.resendRegistration(new ResendCodeRequest(EMAIL)))
                    .hasMessageContaining("fill in the form again");
            verifyNoInteractions(emails);
        }
    }

    @Nested
    class PasswordReset {

        @Test
        void anUnknownAccountGetsTheSameAnswerAndNoEmail() {
            when(accounts.findByIdentifier("nobody")).thenReturn(Optional.empty());

            CodeSentResponse res = service.requestPasswordReset(new ForgotPasswordRequest("nobody"));

            assertThat(res).isEqualTo(new CodeSentResponse(null, 600, 60));
            verifyNoInteractions(emails);
            verify(codes, never()).save(any());
        }

        @Test
        void aKnownAccountIsEmailedAtItsAddress() {
            User u = user(3);
            when(accounts.findByIdentifier("asha")).thenReturn(Optional.of(u));

            CodeSentResponse res = service.requestPasswordReset(new ForgotPasswordRequest("asha"));

            assertThat(res).isEqualTo(new CodeSentResponse(null, 600, 60));
            ArgumentCaptor<EmailCode> saved = ArgumentCaptor.forClass(EmailCode.class);
            verify(codes).save(saved.capture());
            assertThat(saved.getValue().getUser()).isSameAs(u);
            assertThat(saved.getValue().getEmail()).isEqualTo(EMAIL);
            assertThat(saved.getValue().getUsername()).isNull();
            verify(emails).sendPasswordReset(eq(EMAIL), eq("Asha Shrestha"), eq("asha"), anyString(), any());
        }

        @Test
        void tooManyRequestsQuietlySendNothing() {
            when(accounts.findByIdentifier("asha")).thenReturn(Optional.of(user(3)));
            when(codes.lastSentAt(EMAIL)).thenReturn(Optional.of(NOW.minusSeconds(5)));

            CodeSentResponse res = service.requestPasswordReset(new ForgotPasswordRequest("asha"));

            assertThat(res).isEqualTo(new CodeSentResponse(null, 600, 60));
            verifyNoInteractions(emails);
        }

        @Test
        void theRightCodeSetsThePassword() {
            User u = user(3);
            EmailCode c = resetCode(u, "246810");
            when(accounts.findByIdentifier("asha@gmail.com")).thenReturn(Optional.of(u));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.PASSWORD_RESET)).thenReturn(Optional.of(c));

            User result = service.resetPassword(new ResetPasswordRequest("asha@gmail.com", "246810", "newpass1"));

            assertThat(result).isSameAs(u);
            assertThat(c.getClosedAt()).isEqualTo(NOW);
            verify(accounts).setPassword(u, "newpass1");
        }

        @Test
        void aWrongCodeIsCountedAndGetsTheGenericMessage() {
            User u = user(3);
            EmailCode c = resetCode(u, "246810");
            when(accounts.findByIdentifier("asha")).thenReturn(Optional.of(u));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.PASSWORD_RESET)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest("asha", "111111", "newpass1")))
                    .hasMessage(EmailCodeService.RESET_FAILED);
            assertThat(c.getAttempts()).isEqualTo(1);
            verify(accounts, never()).setPassword(any(), any());
        }

        @Test
        void anUnknownAccountGetsTheSameMessage() {
            when(accounts.findByIdentifier("nobody")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest("nobody", "111111", "newpass1")))
                    .hasMessage(EmailCodeService.RESET_FAILED);
        }

        @Test
        void aCodeForAnotherAccountDoesNotWork() {
            User u = user(3);
            EmailCode c = resetCode(user(4), "246810");
            when(accounts.findByIdentifier("asha")).thenReturn(Optional.of(u));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.PASSWORD_RESET)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest("asha", "246810", "newpass1")))
                    .hasMessage(EmailCodeService.RESET_FAILED);
            verify(accounts, never()).setPassword(any(), any());
        }

        @Test
        void aSignUpCodeCannotResetAPassword() {
            // Same address and digits, but hashed for REGISTER: the purpose is part of the hash.
            User u = user(3);
            EmailCode c = resetCode(u, "246810");
            c.setCodeHash(hasher.hash(EmailCodePurpose.REGISTER, EMAIL, "246810"));
            when(accounts.findByIdentifier("asha")).thenReturn(Optional.of(u));
            when(codes.findLatestForUpdate(EMAIL, EmailCodePurpose.PASSWORD_RESET)).thenReturn(Optional.of(c));

            assertThatThrownBy(() -> service.resetPassword(new ResetPasswordRequest("asha", "246810", "newpass1")))
                    .hasMessage(EmailCodeService.RESET_FAILED);
        }
    }
}
